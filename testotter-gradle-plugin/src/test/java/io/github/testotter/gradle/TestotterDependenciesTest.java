package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.engine.TestotterVersion;
import java.nio.file.Path;
import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Dependency;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The dependencies {@link TestotterPlugin} adds (LLD §16.2). */
class TestotterDependenciesTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  private Project project() {
    return PluginFixtures.builder(dir).build();
  }

  private static Project withPlugin(final Project project) {
    project.getPluginManager().apply(TestotterPlugin.ID);
    return project;
  }

  /** The dependencies of a configuration after its dependency actions ran. */
  private static List<String> declared(final Project project, final String configuration) {
    return project
        .getConfigurations()
        .getByName(configuration)
        .getIncoming()
        .getDependencies()
        .stream()
        .map(TestotterDependenciesTest::coordinates)
        .toList();
  }

  private static String coordinates(final Dependency d) {
    return d.getGroup() + ":" + d.getName() + (d.getVersion() == null ? "" : ":" + d.getVersion());
  }

  @Test
  void theManagedSourceSetsGetTestotterJunit() {
    final Project project = withPlugin(project());
    final String junit = "io.github.testotter:testotter-junit:" + TestotterVersion.current();

    assertThat(declared(project, "testotterSupportImplementation")).containsExactly(junit);
    assertThat(declared(project, "testotterTestImplementation"))
        .containsExactly(
            junit,
            "org.junit:junit-bom:" + PluginVersions.load().junit(),
            "org.junit.jupiter:junit-jupiter");
    assertThat(declared(project, "testotterIntegrationTestRuntimeOnly"))
        .containsExactly(
            "org.junit.platform:junit-platform-reporting",
            "org.junit.platform:junit-platform-launcher");
  }

  @Test
  void projectJunitDependenciesWin() {
    final Project project = project();
    project.getPluginManager().apply("java");
    project
        .getDependencies()
        .add("implementation", project.getDependencies().platform("org.junit:junit-bom:5.10.5"));
    project.getDependencies().add("implementation", "org.junit.jupiter:junit-jupiter-api");
    withPlugin(project);
    project
        .getDependencies()
        .add("testotterTestRuntimeOnly", "org.junit.platform:junit-platform-launcher:1.10.5");

    assertThat(declared(project, "testotterTestImplementation"))
        .containsExactlyInAnyOrder(
            "io.github.testotter:testotter-junit:" + TestotterVersion.current(),
            "org.junit:junit-bom:5.10.5",
            "org.junit.jupiter:junit-jupiter-api");
    assertThat(declared(project, "testotterTestRuntimeOnly"))
        .containsExactly(
            "org.junit.platform:junit-platform-reporting",
            "org.junit.platform:junit-platform-launcher:1.10.5");
  }

  @Test
  void theVersionsAreThoseOfThisBuild() {
    final PluginVersions versions = PluginVersions.load();

    assertThat(versions.testotter()).isEqualTo(TestotterVersion.current());
    assertThat(versions.junit()).matches("\\d+\\.\\d+\\.\\d+");
  }
}
