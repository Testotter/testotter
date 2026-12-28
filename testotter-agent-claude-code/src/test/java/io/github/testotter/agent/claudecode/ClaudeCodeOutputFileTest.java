package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.assertj.core.api.Assumptions.assumeThat;

import io.github.testotter.spi.agent.AgentException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The expected output file: inside the working directory, written, acceptable. */
class ClaudeCodeOutputFileTest {

  @TempDir private Path tmp;
  private Harness h;

  @BeforeEach
  void createWorkDir() throws IOException {
    h = new Harness(tmp);
  }

  @Test
  void anOutputFileOutsideTheWorkingDirectoryIsRejected() {
    assertThat(
            catchThrowable(() -> h.generate(h.settings("ok"), h.request("../elsewhere/Out.json"))))
        .isInstanceOf(AgentException.class)
        .hasMessageContaining("is not inside the working directory");
    assertThat(catchThrowable(() -> h.generate(h.settings("ok"), h.request(""))))
        .isInstanceOf(AgentException.class)
        .hasMessageContaining("is not inside the working directory");
  }

  @Test
  void aMissingOrUnacceptableOutputFileFails() throws IOException {
    assertThat(h.failure("nofile")).hasMessage("the claude-code agent did not write sub/Out.json");
    assertThat(h.failure("big"))
        .hasMessage("the claude-code agent wrote sub/Out.json with more than 1 MiB");
    assertThat(h.failure("badutf8"))
        .hasMessage("the claude-code agent wrote sub/Out.json not in UTF-8");
    assertThat(h.workDir.resolve("sub/Out.json")).doesNotExist();
  }

  @Test
  void anOutputFileThatIsALinkIsRejected() throws IOException {
    assumeThat(FakeCli.link(h.tmp.resolve("probe"), h.tmp)).as("symbolic links supported").isTrue();

    assertThat(h.failure("symlink"))
        .hasMessage("the claude-code agent wrote sub/Out.json, not as a regular file");
  }

  @Test
  void anOutputFileThatCannotBeReadFails() throws IOException {
    assumeThat(FakeCli.WINDOWS).as("POSIX permissions").isFalse();

    assertThat(h.failure("unreadable")).hasMessageStartingWith("cannot read sub/Out.json: ");
  }

  @Test
  void anOutputThatCannotBeWrittenBackFails() throws IOException {
    Files.createDirectories(h.workDir.resolve("Out.json/inside"));

    assertThat(catchThrowable(() -> h.generate(h.settings("ok"), h.request("Out.json"))))
        .isInstanceOf(AgentException.class)
        .hasMessageStartingWith("cannot write " + h.workDir.resolve("Out.json").toAbsolutePath());
  }
}
