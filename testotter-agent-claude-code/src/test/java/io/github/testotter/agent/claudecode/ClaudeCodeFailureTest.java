package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.github.testotter.spi.agent.AgentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Runs that fail: an error result, an exit without a result, no credential, no start. */
class ClaudeCodeFailureTest {

  @TempDir private Path tmp;
  private Harness h;

  @BeforeEach
  void createWorkDir() throws IOException {
    h = new Harness(tmp);
  }

  @Test
  void aFailedRunReportsItsSubtypeExitAndDetail() throws IOException {
    assertThat(h.failure("error"))
        .hasMessage("claude-code failed (success, is_error, exit 1): Invalid API key");
  }

  @Test
  void anExitWithoutAResultReportsStandardErrorWithTheKeyMasked() throws IOException {
    final Map<String, String> settings = h.settings("leak");
    settings.put("credential", "anthropic.apiKey");

    final Throwable failure = catchThrowable(() -> h.generate(settings, h.request("Out.json")));

    assertThat(failure)
        .isInstanceOf(AgentException.class)
        .hasMessage("claude-code exited with 2: auth failed for key ***");
  }

  @Test
  void aMissingCredentialFailsBeforeTheCliStarts() {
    final Map<String, String> settings = h.settings("ok");
    settings.put("credential", "other.key");

    assertThat(catchThrowable(() -> h.generate(settings, h.request("Out.json"))))
        .isInstanceOf(AgentException.class)
        .hasMessageStartingWith("no credential other.key for the claude-code adapter");
    assertThat(h.record.resolve("args.txt")).doesNotExist();
  }

  @Test
  void aCommandThatCannotStartFails() throws IOException {
    assumeThat(FakeCli.WINDOWS).as("POSIX execute permission").isFalse();
    final Path notExecutable = Files.writeString(h.tmp.resolve("claude-text"), "plain text");
    final Map<String, String> settings = h.settings("ok");
    settings.put("command", notExecutable.toString());

    final Throwable failure = catchThrowable(() -> h.generate(settings, h.request("Out.json")));

    assertThat(failure).isInstanceOf(AgentException.class).hasMessageStartingWith("cannot start ");
  }

  @Test
  void anEmptyKeyIsPassedButNothingIsMasked() throws IOException {
    final Map<String, String> settings = h.settings("leak");
    settings.put("credential", "empty.key");

    assertThat(catchThrowable(() -> h.generate(settings, h.request("Out.json"))))
        .hasMessage("claude-code exited with 2: auth failed for key");
  }
}
