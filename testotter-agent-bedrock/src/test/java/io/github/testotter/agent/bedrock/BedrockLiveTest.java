package io.github.testotter.agent.bedrock;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/**
 * Smoke test against the real Converse API (LLD §14.2). Excluded from every build unless Gradle
 * runs with {@code -Ptestotter.live=true}; it reads the keys from {@code AWS_ACCESS_KEY_ID}, {@code
 * AWS_SECRET_ACCESS_KEY} and {@code AWS_SESSION_TOKEN}, the region from {@code AWS_REGION} and the
 * model from the system property {@code testotter.live.bedrockModel} (default {@code
 * global.anthropic.claude-opus-5-6}), and spends a few cents:
 *
 * <pre>
 * AWS_REGION=... AWS_ACCESS_KEY_ID=... AWS_SECRET_ACCESS_KEY=... AWS_SESSION_TOKEN=... \
 *     ./gradlew :testotter-agent-bedrock:test -Ptestotter.live=true --tests '*BedrockLiveTest'
 * </pre>
 */
@Tag("live")
class BedrockLiveTest {

  @Test
  void answersWithAJsonObject() throws AgentException {
    final String model =
        System.getProperty("testotter.live.bedrockModel", "global.anthropic.claude-opus-5-6");
    final ObjectNode keys = JsonMapper.builder().build().createObjectNode();
    keys.put("accessKeyId", System.getenv("AWS_ACCESS_KEY_ID"));
    keys.put("secretAccessKey", System.getenv("AWS_SECRET_ACCESS_KEY"));
    Optional.ofNullable(System.getenv("AWS_SESSION_TOKEN"))
        .ifPresent(token -> keys.put("sessionToken", token));
    final Map<String, String> settings =
        Map.of(
            "model",
            model,
            "region",
            System.getenv("AWS_REGION"),
            "inputUsdPerMTok",
            "5",
            "outputUsdPerMTok",
            "25");
    try (AgentAdapter adapter =
        new BedrockAgentAdapterFactory().create(settings, Keys.fixed(keys.toString()))) {
      final AgentResponse response =
          adapter.generate(
              new AgentRequest(
                  "Answer with one JSON object and nothing else.",
                  "Return {\"status\":\"ok\"}.",
                  Path.of("."),
                  Path.of("Out.java"),
                  2000,
                  Duration.ofMinutes(2),
                  Map.of()));

      assertThat(response.rawText()).contains("\"status\"").startsWith("{");
      assertThat(response.usage().outputTokens()).isPositive();
      assertThat(response.usage().costUsd()).isPositive();
    }
  }
}
