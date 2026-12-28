package io.github.testotter.agent.anthropic;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import java.io.IOException;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.Map;
import java.util.ServiceLoader;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class AnthropicAgentAdapterTest {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private final StubMessagesApi stub;
  private final Calls calls;

  AnthropicAgentAdapterTest() throws IOException {
    stub = new StubMessagesApi();
    calls = new Calls(stub);
  }

  @AfterEach
  void stopStub() {
    stub.close();
  }

  @Test
  void sendsTheMessagesRequestWithoutSamplingParameters() throws AgentException {
    calls.generate(calls.settings());

    final StubMessagesApi.Received request = stub.received().get(0);
    assertThat(request.header("x-api-key")).isEqualTo(Calls.KEY);
    assertThat(request.header("anthropic-version")).isEqualTo("2026-10-21");
    assertThat(request.header("content-type")).isEqualTo("application/json");
    assertThat(request.body())
        .isEqualTo(
            "{\"model\":\"claude-opus-5-6\",\"max_tokens\":4096,\"system\":\"You write tests.\","
                + "\"messages\":[{\"role\":\"user\",\"content\":\"Write one.\"}]}");
  }

  @Test
  void optionalSettingsAreSentOnlyWhenSet() throws AgentException {
    calls.generate(calls.settings("maxTokens", "1000", "effort", "high", "temperature", "0"));

    final JsonNode body = JSON.readTree(stub.received().get(0).body());
    assertThat(body.get("max_tokens").asInt()).isEqualTo(1000);
    assertThat(body.at("/output_config/effort").asString()).isEqualTo("high");
    assertThat(body.get("temperature").decimalValue()).isEqualByComparingTo("0");
  }

  @Test
  void returnsTheExtractedJsonWithUsageCostAndModel() throws AgentException {
    stub.reply(
        200,
        "{\"model\":\"claude-opus-5-6\",\"stop_reason\":\"end_turn\",\"content\":["
            + "{\"type\":\"thinking\",\"thinking\":\"\"},"
            + "{\"type\":\"text\",\"text\":\"Here it is:\\n```json\\n{\\\"status\\\": \\\"ok\\\"}\\n```\"}],"
            + "\"usage\":{\"input_tokens\":1000,\"cache_read_input_tokens\":200,"
            + "\"cache_creation_input_tokens\":300,\"output_tokens\":2000}}");

    final AgentResponse response = calls.generate(calls.settings());

    assertThat(response.rawText()).isEqualTo("{\"status\": \"ok\"}");
    assertThat(response.modelId()).isEqualTo("claude-opus-5-6");
    assertThat(response.usage()).isEqualTo(new Usage(1500, 2000, new BigDecimal("0.04600000")));
    assertThat(response.outputFile()).isEmpty();
  }

  @Test
  void priceSettingsOverrideTheTable() throws AgentException {
    final AgentResponse response =
        calls.generate(
            calls.settings(
                "model", "my-proxy-model", "inputUsdPerMTok", "1", "outputUsdPerMTok", "2"));

    assertThat(response.usage().costUsd()).isEqualByComparingTo("0.002");
  }

  @Test
  void overloadAndRateLimitsAreRetried() throws AgentException {
    stub.reply(529, "{\"type\":\"error\",\"error\":{\"type\":\"overloaded_error\"}}")
        .reply(429, "not json");

    final AgentResponse response = calls.generate(calls.settings());

    assertThat(response.rawText()).isEqualTo("{\"status\":\"ok\"}");
    assertThat(stub.received()).hasSize(3);
    assertThat(calls.sleeps).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(4));
  }

  @Test
  void otherErrorsFailWithoutRetryAndWithoutTheKey() {
    stub.reply(
        401,
        "{\"type\":\"error\",\"error\":{\"type\":\"authentication_error\","
            + "\"message\":\"invalid x-api-key\"}}");

    assertThatThrownBy(() -> calls.generate(calls.settings()))
        .isInstanceOf(AgentException.class)
        .hasMessage("the Messages API answered HTTP 401 authentication_error: invalid x-api-key")
        .hasMessageNotContaining(Calls.KEY);
    assertThat(stub.received()).hasSize(1);
  }

  @Test
  void aMissingCredentialFailsBeforeAnyRequest() {
    assertThatThrownBy(
            () -> calls.generate(calls.settings("credential", "my.key"), Calls.credentials("x")))
        .isInstanceOf(AgentException.class)
        .hasMessage(
            "no credential my.key for the anthropic adapter: set ANTHROPIC_API_KEY or configure"
                + " a credential provider");
    assertThat(stub.received()).isEmpty();
  }

  @Test
  // The check interrupts the test thread and clears the flag again.
  @SuppressWarnings("PMD.DoNotUseThreads")
  void anInterruptedCallFailsAndKeepsTheInterrupt() {
    Thread.currentThread().interrupt();

    assertThatThrownBy(() -> calls.generate(calls.settings()))
        .isInstanceOf(AgentException.class)
        .hasMessage("the anthropic call was interrupted");
    assertThat(Thread.interrupted()).isTrue();
  }

  @Test
  void theFactoryIsDiscoveredAndDescribesItsAdapter() {
    final AgentAdapterFactory factory =
        ServiceLoader.load(AgentAdapterFactory.class).stream()
            .map(ServiceLoader.Provider::get)
            .filter(found -> "anthropic".equals(found.id()))
            .findFirst()
            .orElseThrow();

    try (AgentAdapter adapter =
        factory.create(Map.of("model", "claude-opus-5-6"), Calls.credentials("x"))) {
      assertThat(adapter.id()).isEqualTo("anthropic");
      assertThat(adapter.kind()).isEqualTo(AgentKind.MODEL);
      assertThat(adapter)
          .hasToString("anthropic agent adapter (claude-opus-5-6, https://api.anthropic.com)");
    }
  }
}
