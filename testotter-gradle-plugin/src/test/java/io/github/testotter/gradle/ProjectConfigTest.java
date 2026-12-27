package io.github.testotter.gradle;

import static io.github.testotter.gradle.PluginFixtures.dsl;
import static io.github.testotter.gradle.PluginFixtures.project;
import static io.github.testotter.gradle.PluginFixtures.verify;
import static io.github.testotter.gradle.PluginFixtures.write;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import org.gradle.api.Project;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The configuration while Gradle configures the tasks (LLD §16.4). */
class ProjectConfigTest {

  @TempDir Path dir;
  @TempDir Path outside;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  @Test
  void pathsOutsideTheProjectAreNoSources() {
    final Project project = project(dir);
    write(dir.resolve("testotter.yaml"), "testotter: 1\nspecs: [\".\", ../shared]\n");
    write(dir.resolve("specs/a.md"), "x\n");

    assertThat(TestotterCheckTasksTest.sources(project, dir)).isEmpty();
  }

  @Test
  void aConfigurationFileOutsideTheProjectIsNamedByItsPath() {
    final Path file = PluginFixtures.real(outside).resolve("testotter.yaml");
    write(file, "testotter: 1\nlanguage: java\n");
    final Project project = project(dir);
    dsl(project).getConfigFile().set(file.toFile());

    assertThat(verify(project).getConfiguration().get())
        .contains(
            "language = java  # "
                + file.toAbsolutePath().normalize().toString().replace('\\', '/')
                + ":2\n");
  }

  @Test
  void aMissingConfigurationFileFails() {
    final Project project = project(dir);
    dsl(project).getConfigFile().set(dir.resolve("missing.yaml").toFile());

    assertThatThrownBy(() -> verify(project).getConfiguration().get())
        .hasStackTraceContaining("[TOE-603]");
  }
}
