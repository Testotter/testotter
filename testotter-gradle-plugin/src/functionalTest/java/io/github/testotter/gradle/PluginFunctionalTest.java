package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Gradle TestKit builds of {@code projects/managed} (plan T7.1): the plugin applies, compiles
 * support and managed tests, and runs the managed test tasks with the configuration cache.
 */
class PluginFunctionalTest {

  @TempDir Path dir;

  private Path project() {
    try {
      final Path from =
          Path.of(PluginFunctionalTest.class.getResource("/projects/managed").toURI());
      try (Stream<Path> files = Files.walk(from)) {
        for (final Path file : files.toList()) {
          final Path target = dir.resolve(from.relativize(file).toString());
          if (Files.isDirectory(file)) {
            Files.createDirectories(target);
          } else {
            Files.copy(file, target);
          }
        }
      }
      // testotter-junit comes from the repository of this build, JUnit from Maven Central.
      Files.writeString(
          dir.resolve("settings.gradle.kts"),
          """
          rootProject.name = "managed"
          dependencyResolutionManagement {
              repositories {
                  maven { url = uri("%s") }
                  mavenCentral()
              }
          }
          """
              .formatted(
                  Path.of(System.getProperty("testotter.functionalRepo")).toUri().toString()),
          StandardCharsets.UTF_8);
      return dir;
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  private static BuildResult build(final Path project, final String... tasks) {
    final List<String> args = new ArrayList<>(List.of(tasks));
    args.addAll(List.of("--configuration-cache", "--warning-mode=fail", "--stacktrace"));
    return GradleRunner.create()
        .withProjectDir(project.toFile())
        .withPluginClasspath()
        .withArguments(args)
        .forwardOutput()
        .build();
  }

  @Test
  void runsTheManagedUnitTestsAndReusesTheConfigurationCache() throws IOException {
    final Path project = project();

    final BuildResult first = build(project, "testotterTest");
    final BuildResult second = build(project, "testotterTest", "--rerun-tasks");

    assertThat(first.task(":compileTestotterSupportJava").getOutcome())
        .isEqualTo(TaskOutcome.SUCCESS);
    assertThat(first.task(":testotterTest").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(first.getOutput()).contains("Configuration cache entry stored.");
    assertThat(second.getOutput()).contains("Configuration cache entry reused.");
    assertThat(second.task(":testotterTest").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    final Path results = project.resolve("build/test-results/testotterTest");
    try (Stream<Path> files = Files.list(results)) {
      assertThat(files.map(file -> file.getFileName().toString()).filter(n -> n.endsWith(".xml")))
          .containsExactly("TEST-com.acme.RefundSpecTest.xml");
    }
    assertThat(Files.readString(results.resolve("TEST-com.acme.RefundSpecTest.xml")))
        .contains("fullRefundInsideTheWindow")
        .doesNotContain("partialRefundIsNotImplementedYet");
    assertThat(openTestReports(project, "testotterTest")).hasSize(1);
  }

  @Test
  void integrationAndPendingTestsRunOnTheirOwn() throws IOException {
    final Path project = project();

    final BuildResult result = build(project, "testotterIntegrationTest", "testotterPendingTest");

    assertThat(result.task(":testotterIntegrationTest").getOutcome())
        .isEqualTo(TaskOutcome.SUCCESS);
    // The pending test fails, but pending failures never fail the build.
    assertThat(result.task(":testotterPendingTest").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(
            Files.readString(
                project.resolve(
                    "build/test-results/testotterPendingTest/TEST-com.acme.RefundSpecTest.xml")))
        .contains("partialRefundIsNotImplementedYet")
        .contains("<failure")
        .doesNotContain("fullRefundInsideTheWindow");
    assertThat(openTestReports(project, "testotterIntegrationTest")).hasSize(1);
    assertThat(openTestReports(project, "testotterPendingTest")).hasSize(1);
  }

  @Test
  void checkRunsOnlyTheManagedUnitTests() {
    final BuildResult result = build(project(), "check");

    assertThat(result.task(":testotterTest").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(result.task(":testotterIntegrationTest")).isNull();
    assertThat(result.task(":testotterPendingTest")).isNull();
  }

  private static List<Path> openTestReports(final Path project, final String task)
      throws IOException {
    try (Stream<Path> files = Files.walk(project.resolve("build/testotter/test-results/" + task))) {
      return files
          .filter(file -> file.getFileName().toString().startsWith("open-test-report"))
          .toList();
    }
  }
}
