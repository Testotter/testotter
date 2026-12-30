package io.github.testotter.gradle;

import io.github.testotter.gradle.dsl.TestotterExtension;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.plugins.JavaPlugin;

/**
 * The {@code io.github.testotter} plugin (LLD §16.1). It applies the {@code java} plugin, adds the
 * managed source sets and configurations (§16.2), the managed test tasks (§16.4), the {@code
 * testotter} extension (§16.3), {@code testotterConfig} (§26.2) and the deterministic tasks {@code
 * testotterLint} and {@code testotterVerify}, and {@code testotterGenerate} (§16.5).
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
    final PluginVersions versions = PluginVersions.load();
    TestotterDependencies.add(project, sourceSets, versions);
    TestotterTestTasks.register(project, sourceSets);
    final TestotterExtension extension =
        project.getExtensions().create(TestotterExtension.NAME, TestotterExtension.class);
    TestotterConfigTasks.register(project, extension);
    final EngineTaskSetup setup = new EngineTaskSetup(project, extension, sourceSets, versions);
    TestotterCheckTasks.register(project, setup);
    TestotterGenerateTasks.register(project, setup);
  }
}
