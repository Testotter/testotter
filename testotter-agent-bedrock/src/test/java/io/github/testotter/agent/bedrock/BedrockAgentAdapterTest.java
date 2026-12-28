package io.github.testotter.agent.bedrock;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseOutput;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;
import software.amazon.awssdk.services.bedrockruntime.model.ThrottlingException;
import software.amazon.awssdk.services.bedrockruntime.model.TokenUsage;
import software.amazon.awssdk.services.bedrockruntime.model.ToolUseBlock;

class BedrockAgentAdapterTest {

  private final BedrockCalls calls = new BedrockCalls();

  @Test
  void sendsAConverseRequestWithoutSamplingParameters() throws AgentException {
    calls.generate(Keys.settings("global.anthropic.claude-opus-5-6"));

    final ConverseRequest request = calls.fake.requests.get(0);
    assertThat(request.modelId()).isEqualTo("global.anthropic.claude-opus-5-6");
    assertThat(request.system())
        .singleElement()
        .satisfies(s -> assertThat(s.text()).isEqualTo("sys"));
    assertThat(request.messages())
        .singleElement()
        .satisfies(m -> {
          assertThat(m.roleAsString()).isEqualTo("user");
          assertThat(m.content().get(0).text()).isEqualTo("user prompt");
        });
    assertThat(request.inferenceConfig().maxTokens()).isEqualTo(4096);
    assertThat(request.inferenceConfig().temperature()).isNull();
    assertThat(request.overrideConfiguration().orElseThrow().apiCallTimeout()).isPresent();
  }

  @Test
  void aTemperatureIsSentWhenSet() throws AgentException {
    calls.generate(Keys.settings("m", "temperature", "0.5"));

    assertThat(calls.fake.requests.get(0).inferenceConfig().temperature()).isEqualTo(0.5f);
  }

  @Test
  void returnsTheTextWithUsageCostAndTheConfiguredModel() throws AgentException {
    calls.fake.then(
        FakeBedrock.answer(StopReason.END_TURN, 1, 1, "{\"a\":", "1}").toBuilder()
            .usage(
                TokenUsage.builder()
                    .inputTokens(1000)
                    .cacheReadInputTokens(200)
                    .cacheWriteInputTokens(300)
                    .outputTokens(2000)
                    .build())
            .build());

    final AgentResponse response =
        calls.generate(Keys.settings("global.anthropic.claude-opus-5-6"));

    assertThat(response.rawText()).isEqualTo("{\"a\":1}");
    assertThat(response.modelId()).isEqualTo("global.anthropic.claude-opus-5-6");
    assertThat(response.usage()).isEqualTo(new Usage(1500, 2000, new BigDecimal("0.046000")));
    assertThat(response.outputFile()).isEmpty();
  }

  @Test
  void aResponseWithoutUsageCountsZero() throws AgentException {
    calls.fake.then(FakeBedrock.ok().toBuilder().usage(TokenUsage.builder().build()).build());

    assertThat(calls.generate(Keys.settings("m")).usage().inputTokens()).isZero();
  }

  @Test
  void theKeysAreResolvedForEveryCallAndUsed() throws AgentException {
    calls.generate(Keys.settings("m"));

    assertThat(calls.resolvedKeys)
        .singleElement()
        .isInstanceOfSatisfying(
            AwsSessionCredentials.class,
            keys -> {
              assertThat(keys.accessKeyId()).isEqualTo("AKIATEST");
              assertThat(keys.secretAccessKey()).isEqualTo("test-secret");
              assertThat(keys.sessionToken()).isEqualTo("test-token");
            });
  }

  @Test
  void throttlingAndTransportFailuresAreRetried() throws AgentException {
    calls
        .fake
        .then(ThrottlingException.builder().statusCode(429).message("slow down").build())
        .then(SdkClientException.create("connection reset"));

    calls.generate(Keys.settings("m"));

    assertThat(calls.fake.requests).hasSize(3);
    assertThat(calls.sleeps).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(4));
  }

  @Test
  void anEmptySystemPromptIsLeftOutAndNonTextBlocksAreSkipped() throws AgentException {
    calls.systemPrompt = "";
    final ConverseResponse answer = FakeBedrock.answer(StopReason.END_TURN, 1, 1, "x");
    final List<ContentBlock> content = new ArrayList<>(answer.output().message().content());
    content.add(
        0,
        ContentBlock.fromToolUse(
            ToolUseBlock.builder()
                .toolUseId("t1")
                .name("tool")
                .input(Document.fromMap(Map.of()))
                .build()));
    calls.fake.then(
        answer.toBuilder()
            .output(
                ConverseOutput.fromMessage(
                    answer.output().message().toBuilder().content(content).build()))
            .build());

    assertThat(calls.generate(Keys.settings("m")).rawText()).isEqualTo("x");
    assertThat(calls.fake.requests.get(0).hasSystem()).isFalse();
  }

  @Test
  void aStopSequenceAnswerIsAccepted() throws AgentException {
    calls.fake.then(FakeBedrock.answer(StopReason.STOP_SEQUENCE, 1, 1, "x"));

    assertThat(calls.generate(Keys.settings("m")).rawText()).isEqualTo("x");
  }

  @Test
  void keysWithoutATokenAreBasicCredentials() throws AgentException {
    calls.generate(
        Keys.settings("m"),
        Keys.fixed("{\"accessKeyId\":\"AKIA\",\"secretAccessKey\":\"s\",\"sessionToken\":7}"));

    assertThat(calls.resolvedKeys.get(0)).isNotInstanceOf(AwsSessionCredentials.class);
  }

  @Test
  void theFactoryIsDiscoveredAndCreatesARealClient() {
    final AgentAdapterFactory factory =
        ServiceLoader.load(AgentAdapterFactory.class).stream()
            .map(ServiceLoader.Provider::get)
            .filter(found -> "bedrock".equals(found.id()))
            .findFirst()
            .orElseThrow();

    try (AgentAdapter adapter = factory.create(Keys.settings("m"), Keys.fixed(BedrockCalls.KEYS))) {
      assertThat(adapter.id()).isEqualTo("bedrock");
      assertThat(adapter.kind()).isEqualTo(AgentKind.MODEL);
    }
  }
}
