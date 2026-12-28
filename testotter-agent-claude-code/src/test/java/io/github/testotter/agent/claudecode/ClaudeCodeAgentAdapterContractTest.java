package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.tck.AgentAdapterContract;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

/** The {@code claude-code} adapter with a fake CLI passes {@link AgentAdapterContract}. */
class ClaudeCodeAgentAdapterContractTest extends AgentAdapterContract {

  @TempDir private Path tmp;
  private Path ok;
  private Path hang;

  @BeforeEach
  void writeFakes() throws IOException {
    ok = FakeCli.write(tmp.resolve("ok"), "ok", tmp.resolve("record"), "TckTest.java");
    hang = FakeCli.write(tmp.resolve("hang"), "hang", tmp.resolve("record"), "TckTest.java");
  }

  @Override
  protected AgentAdapterFactory extension() {
    return new ClaudeCodeAgentAdapterFactory();
  }

  @Override
  protected Map<String, String> settings() {
    return settings(ok);
  }

  @Override
  protected Optional<Map<String, String>> unresponsiveSettings() {
    return Optional.of(settings(hang));
  }

  @Override
  protected void assertResourcesReleased(final AgentAdapter adapter) {
    assertThat(((ClaudeCodeAgentAdapter) adapter).released())
        .as("no CLI process and no working copy left")
        .isTrue();
  }

  private static Map<String, String> settings(final Path command) {
    return Map.of(
        "model",
        "claude-opus-5-6",
        "command",
        command.toString(),
        "credential",
        "anthropic.apiKey");
  }
}
