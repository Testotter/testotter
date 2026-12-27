package io.github.testotter.gradle;

import java.util.HashSet;
import java.util.Set;
import java.util.function.Predicate;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.artifacts.dsl.DependencyHandler;
import org.gradle.api.tasks.SourceSet;

/**
 * The dependencies the plugin adds (LLD §16.2): {@code testotter-junit} on the three managed source
 * sets; on the two managed test source sets, the JUnit BOM, JUnit Jupiter and the platform launcher
 * unless the project declares them, and {@code junit-platform-reporting} for the Open Test
 * Reporting files of the test tasks (§16.4). JUnit artifacts other than the BOM have no version:
 * the BOM, the project's or the plugin's, decides it.
 */
final class TestotterDependencies {

  static final String GROUP = "io.github.testotter";
  static final String JUNIT_GROUP = "org.junit";
  static final String JUPITER_GROUP = "org.junit.jupiter";
  static final String PLATFORM_GROUP = "org.junit.platform";

  private TestotterDependencies() {}

  static void add(
      final Project project, final TestotterSourceSets sourceSets, final PluginVersions versions) {
    final DependencyHandler dependencies = project.getDependencies();
    final String junit = GROUP + ":testotter-junit:" + versions.testotter();
    for (final SourceSet sourceSet :
        new SourceSet[] {sourceSets.support(), sourceSets.unit(), sourceSets.integration()}) {
      dependencies.add(sourceSet.getImplementationConfigurationName(), junit);
    }
    final Dependency bom = dependencies.platform(JUNIT_GROUP + ":junit-bom:" + versions.junit());
    final Dependency jupiter = dependencies.create(JUPITER_GROUP + ":junit-jupiter");
    final Dependency launcher = dependencies.create(PLATFORM_GROUP + ":junit-platform-launcher");
    final Dependency reporting = dependencies.create(PLATFORM_GROUP + ":junit-platform-reporting");
    for (final SourceSet sourceSet : sourceSets.tests()) {
      final Configuration implementation =
          project.getConfigurations().getByName(sourceSet.getImplementationConfigurationName());
      final Configuration runtimeOnly =
          project.getConfigurations().getByName(sourceSet.getRuntimeOnlyConfigurationName());
      addIfAbsent(implementation, bom, d -> isModule(d, JUNIT_GROUP, "junit-bom"));
      addIfAbsent(implementation, jupiter, d -> JUPITER_GROUP.equals(d.getGroup()));
      addIfAbsent(
          runtimeOnly, launcher, d -> isModule(d, PLATFORM_GROUP, "junit-platform-launcher"));
      runtimeOnly.getDependencies().add(reporting);
    }
  }

  /** Adds a dependency when the configuration is resolved, unless it or a parent declares one. */
  private static void addIfAbsent(
      final Configuration configuration,
      final Dependency dependency,
      final Predicate<Dependency> declared) {
    configuration.withDependencies(own -> {
      final boolean present =
          own.stream().anyMatch(declared)
              || parents(configuration).stream()
                  .anyMatch(parent -> parent.getDependencies().stream().anyMatch(declared));
      if (!present) {
        own.add(dependency);
      }
    });
  }

  private static Set<Configuration> parents(final Configuration configuration) {
    final Set<Configuration> all = new HashSet<>(configuration.getHierarchy());
    all.remove(configuration);
    return all;
  }

  private static boolean isModule(final Dependency d, final String group, final String name) {
    return group.equals(d.getGroup()) && name.equals(d.getName());
  }
}
