package io.github.testotter.agent.anthropic;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;

/**
 * Smoke test against the real Messages API (LLD §14.2). Excluded from every build unless Gradle
 * runs with {@code -Ptestotter.live=true}; it reads the key from {@code ANTHROPIC_API_KEY} and the
 * model from the system property {@code testotter.live.anthropicModel} (default {@code
 * claude-opus-5-6}), and spends a few cents:
 *
 * <pre>
 * ANTHROPIC_API_KEY=... ./gradlew :testotter-agent-anthropic:test -Ptestotter.live=true \
 *     --tests '*AnthropicLiveTest'
 * </pre>
 */
@Tag("live")
class AnthropicLiveTest {

  @Test
  void answersWithAJsonObject() throws AgentException {
    final String model = System.getProperty("testotter.live.anthropicModel", "claude-opus-5-6");
    try (AgentAdapter adapter =
        new AnthropicAgentAdapterFactory()
            .create(
                Map.of("model", model), Calls.credentials(System.getenv("ANTHROPIC_API_KEY")))) {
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
