package io.github.testotter.gradle;

import org.gradle.api.Project;
import org.gradle.api.plugins.JavaBasePlugin;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.api.tasks.testing.Test;

/**
 * The managed test tasks (LLD §16.4): {@code testotterTest} (wired to {@code check}) and {@code
 * testotterIntegrationTest} run their source set without the tag {@code testotter-pending}; {@code
 * testotterPendingTest} runs only that tag from both and never fails the build. All three write
 * Open Test Reporting files.
 */
final class TestotterTestTasks {

  static final String PENDING_TAG = "testotter-pending";
  static final String PENDING_TASK = "testotterPendingTest";

  private TestotterTestTasks() {}

  static void register(final Project project, final TestotterSourceSets sourceSets) {
    final TaskProvider<Test> unit =
        managed(project, sourceSets.unit(), "Runs the managed unit tests.");
    managed(project, sourceSets.integration(), "Runs the managed integration tests.");
    project
        .getTasks()
        .register(
            PENDING_TASK,
            Test.class,
            task -> {
              configure(
                  task, "Runs the pending managed tests; their failures never fail the build.");
              task.setTestClassesDirs(
                  sourceSets
                      .unit()
                      .getOutput()
                      .getClassesDirs()
                      .plus(sourceSets.integration().getOutput().getClassesDirs()));
              task.setClasspath(
                  sourceSets
                      .unit()
                      .getRuntimeClasspath()
                      .plus(sourceSets.integration().getRuntimeClasspath()));
              task.useJUnitPlatform(options -> options.includeTags(PENDING_TAG));
              task.setIgnoreFailures(true);
            });
    project
        .getTasks()
        .named(JavaBasePlugin.CHECK_TASK_NAME)
        .configure(check -> check.dependsOn(unit));
  }

  private static TaskProvider<Test> managed(
      final Project project, final SourceSet sourceSet, final String description) {
    return project
        .getTasks()
        .register(
            sourceSet.getName(),
            Test.class,
            task -> {
              configure(task, description);
              task.setTestClassesDirs(sourceSet.getOutput().getClassesDirs());
              task.setClasspath(sourceSet.getRuntimeClasspath());
              task.useJUnitPlatform(options -> options.excludeTags(PENDING_TAG));
            });
  }

  private static void configure(final Test task, final String description) {
    task.setDescription(description);
    task.setGroup(JavaBasePlugin.VERIFICATION_GROUP);
    OpenTestReporting.enable(task);
  }
}
