package io.github.testotter.gradle;

import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.gradle.dsl.TestotterExtension;
import java.io.File;
import java.util.ArrayList;
import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.artifacts.dsl.DependencyHandler;
import org.gradle.api.file.ConfigurableFileTree;
import org.gradle.api.file.FileCollection;
import org.gradle.api.model.ObjectFactory;
import org.gradle.api.plugins.JavaBasePlugin;
import org.gradle.api.provider.Provider;
import org.gradle.api.provider.ProviderFactory;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.TaskProvider;

/**
 * Registers {@code testotterLint} and {@code testotterVerify} and wires them into {@code check}
 * (LLD §16.4). Steering pack coordinates from the configuration become dependencies of {@code
 * testotterSteering}.
 */
final class TestotterCheckTasks {

  static final String LINT_TASK = "testotterLint";
  static final String VERIFY_TASK = "testotterVerify";

  private TestotterCheckTasks() {}

  static void register(
      final Project project,
      final TestotterExtension extension,
      final TestotterSourceSets sourceSets) {
    final Provider<TestotterConfig> config = ProjectConfig.of(project, extension);
    steeringPacks(project, config);
    final TaskProvider<TestotterLintTask> lint =
        project
            .getTasks()
            .register(
                LINT_TASK,
                TestotterLintTask.class,
                task -> {
                  configure(task, project, extension, sourceSets, config);
                  task.setDescription("Checks the specifications against the lint rules.");
                  task.getCompileClasspath().from(sourceSets.main().getCompileClasspath());
                  task.getReport().set(task.getOutputDir().file("lint/lint.json"));
                });
    final ProviderFactory providers = project.getProviders();
    final Provider<String> day =
        providers
            .gradleProperty(TestotterVerifyTask.EVALUATION_DATE_PROPERTY)
            .orElse(providers.of(UtcDate.class, spec -> {}));
    final TaskProvider<TestotterVerifyTask> verify =
        project
            .getTasks()
            .register(
                VERIFY_TASK,
                TestotterVerifyTask.class,
                task -> {
                  configure(task, project, extension, sourceSets, config);
                  task.setDescription("Checks that the managed tests match the specifications.");
                  task.getEvaluationDay().set(day);
                  task.getEvaluationDate()
                      .set(
                          config.flatMap(c ->
                              c.verify().pendingEnabled() ? day : providers.provider(() -> null)));
                  task.getReport().set(task.getOutputDir().file("verify/verify.json"));
                });
    project
        .getTasks()
        .named(JavaBasePlugin.CHECK_TASK_NAME)
        .configure(check -> check.dependsOn(lint, verify));
  }

  private static void configure(
      final TestotterEngineTask task,
      final Project project,
      final TestotterExtension extension,
      final TestotterSourceSets sourceSets,
      final Provider<TestotterConfig> config) {
    task.setGroup(JavaBasePlugin.VERIFICATION_GROUP);
    task.getProjectDir().set(project.getLayout().getProjectDirectory());
    task.getConfigFile().set(extension.getConfigFile());
    task.getOverrides()
        .set(project.provider(() -> DslOverrides.of(extension, project.getProjectDir().toPath())));
    task.getConfiguration().set(config.map(c -> c.effective().render()));
    task.getMainSources().from(sources(sourceSets.main()));
    task.getSupportSources().from(sources(sourceSets.support()));
    task.getManagedTestSources()
        .from(sources(sourceSets.unit()), sources(sourceSets.integration()));
    task.getHandWrittenTestSources().from(sources(handWritten(project)));
    task.getSources().from(inputs(project, task, config));
    task.getSteeringPacks().from(configuration(project, TestotterConfigurations.STEERING));
    task.getExtensionJars().from(configuration(project, TestotterConfigurations.EXTENSIONS));
    task.getOutputDir().set(project.getLayout().getBuildDirectory().dir("testotter"));
  }

  /** The files under the project directory that the engine reads, by include pattern. */
  private static Provider<ConfigurableFileTree> inputs(
      final Project project,
      final TestotterEngineTask task,
      final Provider<TestotterConfig> config) {
    final ObjectFactory objects = project.getObjects();
    final File dir = project.getProjectDir();
    return config.map(c -> {
      final List<File> sourceDirs = new ArrayList<>();
      sourceDirs.addAll(task.getMainSources().getFiles());
      sourceDirs.addAll(task.getSupportSources().getFiles());
      sourceDirs.addAll(task.getManagedTestSources().getFiles());
      sourceDirs.addAll(task.getHandWrittenTestSources().getFiles());
      final ConfigurableFileTree tree = objects.fileTree().from(dir);
      tree.include(ProjectConfig.inputPatterns(c, dir.toPath(), sourceDirs));
      return tree;
    });
  }

  /**
   * Each steering pack coordinate of the configuration is a {@code testotterSteering} dependency.
   */
  private static void steeringPacks(final Project project, final Provider<TestotterConfig> config) {
    final DependencyHandler dependencies = project.getDependencies();
    configuration(project, TestotterConfigurations.STEERING)
        .getDependencies()
        .addAllLater(
            project
                .getObjects()
                .listProperty(Dependency.class)
                .value(
                    config.map(
                        c -> c.steering().packs().stream().map(dependencies::create).toList())));
  }

  private static FileCollection sources(final SourceSet sourceSet) {
    return sourceSet.getJava().getSourceDirectories();
  }

  private static SourceSet handWritten(final Project project) {
    return project
        .getExtensions()
        .getByType(SourceSetContainer.class)
        .getByName(SourceSet.TEST_SOURCE_SET_NAME);
  }

  private static Configuration configuration(final Project project, final String name) {
    return project.getConfigurations().getByName(name);
  }
}
