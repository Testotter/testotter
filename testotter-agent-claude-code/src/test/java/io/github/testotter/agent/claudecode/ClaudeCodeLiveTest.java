package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Smoke test against the real Claude Code CLI (LLD §14.2). Excluded from every build unless Gradle
 * runs with {@code -Ptestotter.live=true}. It runs {@code claude} from {@code PATH} with the pinned
 * flags (so it also checks that the installed CLI accepts them, with a prompt on standard input),
 * passes the key from {@code ANTHROPIC_API_KEY} (needed by {@code --bare}), takes the model from
 * the system property {@code testotter.live.claudeCodeModel} (default {@code claude-opus-5-6}), and
 * spends a few cents:
 *
 * <pre>
 * ANTHROPIC_API_KEY=... ./gradlew :testotter-agent-claude-code:test -Ptestotter.live=true \
 *     --tests '*ClaudeCodeLiveTest'
 * </pre>
 */
@Tag("live")
class ClaudeCodeLiveTest {

  @Test
  void writesTheExpectedOutputFile(@TempDir final Path workDir) throws AgentException {
    final String model = System.getProperty("testotter.live.claudeCodeModel", "claude-opus-5-6");
    final String key = System.getenv("ANTHROPIC_API_KEY");
    final CredentialProvider credentials =
        new CredentialProvider() {
          @Override
          public String id() {
            return "live-credentials";
          }

          @Override
          public String spiRange() {
            return "[0.1,1.0)";
          }

          @Override
          public Optional<Credential> resolve(final String name) {
            return Optional.ofNullable(key).map(k -> new Credential(name, k));
          }
        };
    try (AgentAdapter adapter =
        new ClaudeCodeAgentAdapterFactory()
            .create(Map.of("model", model, "credential", "anthropic.apiKey"), credentials)) {
      final AgentResponse response =
          adapter.generate(
              new AgentRequest(
                  "You write files exactly as asked.",
                  "Write the JSON object {\"status\":\"ok\"} to the file out/answer.json in the"
                      + " current directory, and nothing else.",
                  workDir,
                  workDir.resolve("out/answer.json"),
                  2000,
                  Duration.ofMinutes(3),
                  Map.of()));

      assertThat(response.rawText()).contains("\"status\"");
      assertThat(response.outputFile()).contains(workDir.resolve("out/answer.json"));
      assertThat(response.usage().outputTokens()).isPositive();
      assertThat(response.usage().costUsd()).isPositive();
    }
  }
}
