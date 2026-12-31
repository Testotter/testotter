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

/**
 * Configures the tasks that run the engine (LLD §16.4): configuration, layout, inputs, steering
 * packs, extensions and the evaluation date. Steering pack coordinates from the configuration
 * become dependencies of {@code testotterSteering}, the generation modules those of {@code
 * testotterGenerator}.
 */
final class EngineTaskSetup {

  private final Project project;
  private final TestotterExtension extension;
  private final TestotterSourceSets sourceSets;
  private final Provider<TestotterConfig> config;

  EngineTaskSetup(
      final Project project,
      final TestotterExtension extension,
      final TestotterSourceSets sourceSets,
      final PluginVersions versions) {
    this.project = project;
    this.extension = extension;
    this.sourceSets = sourceSets;
    this.config = ProjectConfig.of(project, extension);
    steeringPacks();
    generator(versions.testotter());
  }

  /** The configuration while Gradle configures the tasks. */
  Provider<TestotterConfig> config() {
    return config;
  }

  /** The managed source sets. */
  TestotterSourceSets sourceSets() {
    return sourceSets;
  }

  /** Configures a task in group {@code verification}. */
  void engine(final TestotterEngineTask task, final String description) {
    task.setGroup(JavaBasePlugin.VERIFICATION_GROUP);
    task.setDescription(description);
    task.getProjectDir().set(project.getLayout().getProjectDirectory());
    task.getConfigFile().set(extension.getConfigFile());
    task.getOverrides()
        .set(project.provider(() -> DslOverrides.of(extension, project.getProjectDir().toPath())));
    task.getConfiguration().set(config.map(c -> c.effective().render()));
    task.getMainSources().from(sources(sourceSets.main()));
    task.getSupportSources().from(sources(sourceSets.support()));
    task.getManagedTestSources()
        .from(sources(sourceSets.unit()), sources(sourceSets.integration()));
    task.getHandWrittenTestSources().from(sources(handWritten()));
    task.getSources().from(inputs(task));
    task.getSteeringPacks().from(configuration(TestotterConfigurations.STEERING));
    task.getExtensionJars().from(configuration(TestotterConfigurations.EXTENSIONS));
    task.getOutputDir().set(project.getLayout().getBuildDirectory().dir("testotter"));
  }

  /**
   * Configures a task that depends on the evaluation date: {@code -Ptestotter.evaluationDate} or
   * today in UTC, an input only when pending is enabled.
   */
  void dated(final TestotterDatedTask task, final String description) {
    engine(task, description);
    final ProviderFactory providers = project.getProviders();
    final Provider<String> day =
        providers
            .gradleProperty(TestotterDatedTask.EVALUATION_DATE_PROPERTY)
            .orElse(providers.of(UtcDate.class, spec -> {}));
    task.getEvaluationDay().set(day);
    task.getEvaluationDate()
        .set(
            config.flatMap(
                c -> c.verify().pendingEnabled() ? day : providers.provider(() -> null)));
  }

  /** The files under the project directory that the engine reads, by include pattern. */
  private Provider<ConfigurableFileTree> inputs(final TestotterEngineTask task) {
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
  private void steeringPacks() {
    final DependencyHandler dependencies = project.getDependencies();
    configuration(TestotterConfigurations.STEERING)
        .getDependencies()
        .addAllLater(
            project
                .getObjects()
                .listProperty(Dependency.class)
                .value(
                    config.map(
                        c -> c.steering().packs().stream().map(dependencies::create).toList())));
  }

  /**
   * {@code testotterGenerator} gets {@code testotter-generate}, the configured built-in adapter and
   * {@code testotter-credentials-aws}; the configuration is read only when it is resolved.
   */
  private void generator(final String version) {
    final DependencyHandler dependencies = project.getDependencies();
    configuration(TestotterConfigurations.GENERATOR)
        .getDependencies()
        .addAllLater(
            project
                .getObjects()
                .listProperty(Dependency.class)
                .value(
                    config.map(c ->
                        GeneratorDependencies.of(c, version).stream()
                            .map(dependencies::create)
                            .toList())));
  }

  private static FileCollection sources(final SourceSet sourceSet) {
    return sourceSet.getJava().getSourceDirectories();
  }

  private SourceSet handWritten() {
    return project
        .getExtensions()
        .getByType(SourceSetContainer.class)
        .getByName(SourceSet.TEST_SOURCE_SET_NAME);
  }

  private Configuration configuration(final String name) {
    return project.getConfigurations().getByName(name);
  }
}
