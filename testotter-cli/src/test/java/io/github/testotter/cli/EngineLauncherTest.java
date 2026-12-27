package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import picocli.CommandLine;

/** How the CLI options become the engine environment. */
class EngineLauncherTest {

  @TempDir Path tempDir;

  private CliPaths paths() {
    return new CliPaths(new CommandLine(new VerifyCommand()), tempDir, Path.of(""));
  }

  @Test
  void theClasspathIsSplitAtTheSeparatorAndResolvedInTheWorkingDirectory() {
    assertThat(EngineLauncher.classpath(paths(), "lib/a.jar::classes", ":"))
        .containsExactly(tempDir.resolve("lib/a.jar"), tempDir.resolve("classes"));
    assertThat(EngineLauncher.classpath(paths(), "lib/a.jar;build/../classes;", ";"))
        .containsExactly(tempDir.resolve("lib/a.jar"), tempDir.resolve("classes"));
    assertThat(EngineLauncher.classpath(paths(), "", ":")).isEmpty();
  }

  @Test
  void projectPathsUseSlashes() {
    assertThat(paths().inProject("--spec", Path.of("specs", "refund.md")))
        .isEqualTo("specs/refund.md");
    assertThat(CliPaths.slashes(Path.of("a\\b"))).isEqualTo("a/b");
  }

  @Test
  void aCommandOutputPicksTheFormat() {
    final CommandOutput output = new CommandOutput("text", "json", false);

    assertThat(output.in(Format.TEXT)).isEqualTo("text");
    assertThat(output.in(Format.JSON)).isEqualTo("json");
  }
}
