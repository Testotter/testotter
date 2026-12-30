package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.tasks.SourceSet;
import org.gradle.api.tasks.SourceSetContainer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Source sets and configurations of {@link TestotterPlugin} (LLD §16.2). */
class TestotterPluginTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  private Project project() {
    final Project project = PluginFixtures.builder(dir).build();
    project.getPluginManager().apply(TestotterPlugin.ID);
    return project;
  }

  private static SourceSet sourceSet(final Project project, final String name) {
    return project.getExtensions().getByType(SourceSetContainer.class).getByName(name);
  }

  @Test
  void appliesTheJavaPlugin() {
    assertThat(project().getPluginManager().hasPlugin("java")).isTrue();
  }

  @Test
  void managedSourceSetsHaveTheirDirectories() {
    final Project project = project();

    assertThat(sourceSet(project, "testotterSupport").getJava().getSrcDirs())
        .containsExactly(dir.resolve("src/testotterSupport/java").toFile());
    assertThat(sourceSet(project, "testotterTest").getJava().getSrcDirs())
        .containsExactly(dir.resolve("src/testotterTest/java").toFile());
    assertThat(sourceSet(project, "testotterIntegrationTest").getJava().getSrcDirs())
        .containsExactly(dir.resolve("src/testotterIntegrationTest/java").toFile());
  }

  @Test
  void managedConfigurationsExtendTheSourceSetsTheySee() {
    // The class path wiring itself is proven by compiling in the functional tests.
    final Project project = project();

    assertThat(parents(project, "testotterSupportImplementation")).contains("implementation");
    assertThat(parents(project, "testotterSupportRuntimeOnly")).contains("runtimeOnly");
    for (final String name : new String[] {"testotterTest", "testotterIntegrationTest"}) {
      assertThat(parents(project, name + "Implementation"))
          .contains("testotterSupportImplementation");
      assertThat(parents(project, name + "RuntimeOnly")).contains("testotterSupportRuntimeOnly");
    }
  }

  private static java.util.List<String> parents(final Project project, final String name) {
    return project.getConfigurations().getByName(name).getExtendsFrom().stream()
        .map(Configuration::getName)
        .toList();
  }

  @Test
  void ownConfigurationsAreResolvableOnly() {
    final Project project = project();

    for (final String name :
        new String[] {"testotterSteering", "testotterGenerator", "testotterExtensions"}) {
      final Configuration configuration = project.getConfigurations().getByName(name);
      assertThat(configuration.isCanBeResolved()).as(name).isTrue();
      assertThat(configuration.isCanBeConsumed()).as(name).isFalse();
      assertThat(configuration.getDescription()).as(name).isNotBlank();
    }
    // testotterGenerator has the generation modules (GenerateTaskTest); the others stay empty.
    assertThat(project.getConfigurations().getByName("testotterSteering").getDependencies())
        .isEmpty();
    assertThat(project.getConfigurations().getByName("testotterExtensions").getDependencies())
        .isEmpty();
  }
}
