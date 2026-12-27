package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.testing.Test;
import org.gradle.api.tasks.testing.junitplatform.JUnitPlatformOptions;
import org.gradle.process.CommandLineArgumentProvider;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.io.TempDir;

/** The managed test tasks of {@link TestotterPlugin} (LLD §16.4). */
class TestotterTestTasksTest {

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

  private static Test task(final Project project, final String name) {
    return (Test) project.getTasks().getByName(name);
  }

  private static JUnitPlatformOptions options(final Test task) {
    return (JUnitPlatformOptions) task.getOptions();
  }

  @org.junit.jupiter.api.Test
  void managedTestsExcludePendingAndOnlyUnitTestsRunInCheck() {
    final Project project = project();
    final SourceSetContainer sourceSets =
        project.getExtensions().getByType(SourceSetContainer.class);

    for (final String name : new String[] {"testotterTest", "testotterIntegrationTest"}) {
      final Test task = task(project, name);
      assertThat(options(task).getExcludeTags()).containsExactly("testotter-pending");
      assertThat(options(task).getIncludeTags()).isEmpty();
      assertThat(task.getTestClassesDirs().getFiles())
          .isEqualTo(sourceSets.getByName(name).getOutput().getClassesDirs().getFiles());
      assertThat(task.getIgnoreFailures()).isFalse();
      assertThat(task.getGroup()).isEqualTo("verification");
    }
    assertThat(project.getTasks().getByName("check").getTaskDependencies().getDependencies(null))
        .extracting(Task::getName)
        .contains("testotterTest")
        .doesNotContain("testotterIntegrationTest", "testotterPendingTest");
  }

  @org.junit.jupiter.api.Test
  void pendingTestsRunFromBothSourceSetsAndNeverFail() {
    final Project project = project();
    final Test task = task(project, "testotterPendingTest");

    assertThat(options(task).getIncludeTags()).containsExactly("testotter-pending");
    assertThat(task.getIgnoreFailures()).isTrue();
    assertThat(task.getTestClassesDirs().getFiles())
        .contains(
            dir.resolve("build/classes/java/testotterTest").toFile(),
            dir.resolve("build/classes/java/testotterIntegrationTest").toFile());
  }

  @org.junit.jupiter.api.Test
  void everyManagedTestTaskWritesOpenTestReports() {
    final Project project = project();

    for (final String name :
        new String[] {"testotterTest", "testotterIntegrationTest", "testotterPendingTest"}) {
      final Test task = task(project, name);
      assertThat(task.getSystemProperties())
          .containsEntry("junit.platform.reporting.open.xml.enabled", "true");
      assertThat(task.getJvmArgumentProviders())
          .singleElement()
          .isInstanceOfSatisfying(
              OpenTestReporting.class,
              provider ->
                  assertThat(provider.getOutputDir().get().getAsFile())
                      .isEqualTo(dir.resolve("build/testotter/test-results/" + name).toFile()));
      assertThat(
              task.getJvmArgumentProviders().stream()
                  .flatMap(TestotterTestTasksTest::arguments)
                  .toList())
          .containsExactly(
              "-Djunit.platform.reporting.output.dir="
                  + dir.resolve("build/testotter/test-results/" + name).toAbsolutePath()
                  + java.io.File.separator
                  + "{uniqueNumber}");
    }
  }

  @org.junit.jupiter.api.Test
  void reportsOfEarlierRunsAreDeleted() throws IOException {
    final Project project = project();
    final Path results = dir.resolve("build/testotter/test-results/testotterTest");
    Files.createDirectories(results.resolve("1"));
    Files.writeString(results.resolve("1/open-test-report.xml"), "<old/>", StandardCharsets.UTF_8);
    final Test task = task(project, "testotterTest");

    task.getActions().getFirst().execute(task);

    assertThat(results).isEmptyDirectory();
  }

  @org.junit.jupiter.api.Test
  void aMissingReportDirectoryIsFine() {
    final Project project = project();
    final Test task = task(project, "testotterIntegrationTest");

    task.getActions().getFirst().execute(task);

    assertThat(dir.resolve("build/testotter/test-results/testotterIntegrationTest")).doesNotExist();
  }

  private static java.util.stream.Stream<String> arguments(
      final CommandLineArgumentProvider provider) {
    return java.util.stream.StreamSupport.stream(provider.asArguments().spliterator(), false);
  }
}
