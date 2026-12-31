package io.github.testotter.gradle;

import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.artifacts.ConfigurationContainer;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.TaskContainer;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.jvm.toolchain.JavaToolchainService;

/**
 * Registers {@code testotterGenerate} (LLD §16.4, §16.5). Every task that reads managed tests,
 * specs or locks runs after it, so {@code ./gradlew testotterGenerate check} checks what it wrote.
 */
final class TestotterGenerateTasks {

  static final String GENERATE_TASK = "testotterGenerate";

  private TestotterGenerateTasks() {}

  static void register(final Project project, final EngineTaskSetup setup) {
    final TaskContainer tasks = project.getTasks();
    final ConfigurationContainer configurations = project.getConfigurations();
    final TestotterSourceSets sourceSets = setup.sourceSets();
    final SourceSet main = sourceSets.main();
    final SourceSet unit = sourceSets.unit();
    final SourceSet integration = sourceSets.integration();
    final JavaToolchainService toolchains =
        project.getExtensions().getByType(JavaToolchainService.class);
    final JavaPluginExtension java = project.getExtensions().getByType(JavaPluginExtension.class);
    final TaskProvider<TestotterGenerateTask> generate =
        tasks.register(
            GENERATE_TASK,
            TestotterGenerateTask.class,
            task -> {
              setup.engine(
                  task, "Generates managed tests for the clauses with the configured agent.");
              task.getGeneratorClasspath()
                  .from(configurations.getByName(TestotterConfigurations.GENERATOR));
              task.getCompileClasspath()
                  .from(
                      main.getOutput(),
                      configurations.getByName(unit.getCompileClasspathConfigurationName()));
              task.getTestRuntimeClasspath()
                  .from(
                      main.getOutput(),
                      configurations.getByName(unit.getRuntimeClasspathConfigurationName()));
              task.getIntegrationCompileClasspath()
                  .from(
                      main.getOutput(),
                      configurations.getByName(integration.getCompileClasspathConfigurationName()));
              task.getIntegrationRuntimeClasspath()
                  .from(
                      main.getOutput(),
                      configurations.getByName(integration.getRuntimeClasspathConfigurationName()));
              task.getJavaLauncher().convention(toolchains.launcherFor(java.getToolchain()));
            });
    final List<String> after =
        List.of(
            unit.getCompileJavaTaskName(),
            integration.getCompileJavaTaskName(),
            TestotterCheckTasks.LINT_TASK,
            TestotterCheckTasks.VERIFY_TASK,
            TestotterCheckTasks.COVERAGE_TASK,
            TestotterCheckTasks.BASELINE_TASK,
            TestotterCheckTasks.IMPACT_TASK,
            TestotterCheckTasks.LOCK_TASK);
    after.forEach(name -> tasks.named(name).configure(task -> task.mustRunAfter(generate)));
  }
}
