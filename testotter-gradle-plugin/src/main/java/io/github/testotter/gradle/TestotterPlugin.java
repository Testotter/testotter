package io.github.testotter.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPlugin;

/**
 * The {@code io.github.testotter} plugin (LLD §16.1). It applies the {@code java} plugin, adds the
 * managed source sets and configurations (§16.2) and the managed test tasks (§16.4).
 */
public final class TestotterPlugin implements Plugin<Project> {

  /** The plugin ID. */
  public static final String ID = "io.github.testotter";

  /** Creates the plugin; Gradle calls this constructor. */
  public TestotterPlugin() {
    // Stateless: everything happens in apply().
  }

  @Override
  public void apply(final Project project) {
    project.getPluginManager().apply(JavaPlugin.class);
    final TestotterSourceSets sourceSets = TestotterSourceSets.create(project);
    TestotterConfigurations.create(project);
    TestotterDependencies.add(project, sourceSets, PluginVersions.load());
    TestotterTestTasks.register(project, sourceSets);
  }
}
