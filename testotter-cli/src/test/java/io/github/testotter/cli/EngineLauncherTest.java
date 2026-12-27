package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;

/** How the CLI options become the engine environment. */
class EngineLauncherTest {

  @Test
  void theClasspathIsSplitAtThePathSeparatorAndResolvedInTheProject() {
    final Path project = Path.of("project").toAbsolutePath();

    assertThat(
            EngineLauncher.classpath(
                project, "lib/a.jar" + File.pathSeparator + File.pathSeparator + "classes"))
        .containsExactly(project.resolve("lib/a.jar"), project.resolve("classes"));
    assertThat(EngineLauncher.classpath(project, "")).isEmpty();
  }

  @Test
  void aCommandOutputPicksTheFormat() {
    final CommandOutput output = new CommandOutput("text", "json", false);

    assertThat(output.in(Format.TEXT)).isEqualTo("text");
    assertThat(output.in(Format.JSON)).isEqualTo("json");
  }
}
