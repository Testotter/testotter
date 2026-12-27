package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.gradle.dsl.TestotterExtension;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code testotterConfig} (LLD §16.3, §26.2). */
class TestotterConfigTaskTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  private Project project() {
    final Project project = PluginFixtures.builder(dir).build();
    project.getPluginManager().apply(TestotterPlugin.ID);
    return project;
  }

  private static TestotterConfigTask task(final Project project) {
    return (TestotterConfigTask) project.getTasks().getByName("testotterConfig");
  }

  @Test
  void loadsTheConfiguredFileWithTheDslOverrides() throws IOException {
    final Project project = project();
    Files.writeString(
        dir.resolve("custom.yaml"), "testotter: 1\nlanguage: java\n", StandardCharsets.UTF_8);
    final TestotterExtension dsl = project.getExtensions().getByType(TestotterExtension.class);
    dsl.getConfigFile().set(dir.resolve("custom.yaml").toFile());
    dsl.getCoverage().getMinStrong().set(0.5);
    final TestotterConfigTask task = task(project);

    task.print();

    assertThat(task.load().effective().render())
        .contains("language = java  # custom.yaml:2\n")
        .contains("coverage.minStrong = 0.5  # gradle\n");
    assertThat(task.getGroup()).isEqualTo("help");
  }

  @Test
  void aTestotterErrorFailsWithCodeAndHint() throws IOException {
    Files.writeString(dir.resolve("testotter.yaml"), "testotter: 2\n", StandardCharsets.UTF_8);
    final TestotterConfigTask task = task(project());

    assertThatThrownBy(task::print)
        .isInstanceOf(GradleException.class)
        .hasMessageContaining("[TOE-601]")
        .hasMessageContaining("\nhint: ");
  }
}
