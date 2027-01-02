package io.github.testotter.gradle;

import org.gradle.api.Project;
import org.gradle.api.artifacts.ConfigurationContainer;
import org.gradle.api.file.FileCollection;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;

/**
 * The managed source sets (LLD §16.2): {@code testotterSupport} sees {@code main}; {@code
 * testotterTest} and {@code testotterIntegrationTest} see {@code testotterSupport} and {@code
 * main}. Their implementation and runtime-only configurations extend those of the source sets they
 * see, like {@code test} extends {@code main}.
 *
 * @param main the main source set
 * @param support {@code testotterSupport}
 * @param unit {@code testotterTest}
 * @param integration {@code testotterIntegrationTest}
 */
record TestotterSourceSets(
    SourceSet main, SourceSet support, SourceSet unit, SourceSet integration) {

  static final String SUPPORT_NAME = "testotterSupport";
  static final String UNIT_NAME = "testotterTest";
  static final String INTEGRATION_NAME = "testotterIntegrationTest";

  static TestotterSourceSets create(final Project project) {
    final SourceSetContainer sourceSets =
        project.getExtensions().getByType(SourceSetContainer.class);
    final ConfigurationContainer configurations = project.getConfigurations();
    final SourceSet main = sourceSets.getByName(SourceSet.MAIN_SOURCE_SET_NAME);
    final SourceSet support = sourceSets.create(SUPPORT_NAME);
    see(support, main.getOutput(), main, configurations);
    final FileCollection supportAndMain = support.getOutput().plus(main.getOutput());
    final SourceSet unit = sourceSets.create(UNIT_NAME);
    see(unit, supportAndMain, support, configurations);
    final SourceSet integration = sourceSets.create(INTEGRATION_NAME);
    see(integration, supportAndMain, support, configurations);
    return new TestotterSourceSets(main, support, unit, integration);
  }

  /** The managed test source sets. */
  SourceSet[] tests() {
    return new SourceSet[] {unit, integration};
  }

  private static void see(
      final SourceSet sourceSet,
      final FileCollection classes,
      final SourceSet parent,
      final ConfigurationContainer configurations) {
    sourceSet.setCompileClasspath(sourceSet.getCompileClasspath().plus(classes));
    sourceSet.setRuntimeClasspath(sourceSet.getRuntimeClasspath().plus(classes));
    configurations
        .getByName(sourceSet.getImplementationConfigurationName())
        .extendsFrom(configurations.getByName(parent.getImplementationConfigurationName()));
    configurations
        .getByName(sourceSet.getRuntimeOnlyConfigurationName())
        .extendsFrom(configurations.getByName(parent.getRuntimeOnlyConfigurationName()));
  }
}
