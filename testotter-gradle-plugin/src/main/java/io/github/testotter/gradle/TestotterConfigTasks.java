package io.github.testotter.gradle;

import io.github.testotter.gradle.dsl.TestotterExtension;
import org.gradle.api.Project;

/** Registers {@code testotterConfig} (LLD §26.2). */
final class TestotterConfigTasks {

  static final String CONFIG_TASK = "testotterConfig";

  private TestotterConfigTasks() {}

  static void register(final Project project, final TestotterExtension extension) {
    project
        .getTasks()
        .register(
            CONFIG_TASK,
            TestotterConfigTask.class,
            task -> {
              task.setDescription(
                  "Prints the effective Testotter configuration and the source of each value.");
              task.setGroup("help");
              task.getProjectDir().set(project.getLayout().getProjectDirectory());
              task.getConfigFile().set(extension.getConfigFile());
              task.getOverrides()
                  .set(
                      project.provider(
                          () -> DslOverrides.of(extension, project.getProjectDir().toPath())));
            });
  }
}
