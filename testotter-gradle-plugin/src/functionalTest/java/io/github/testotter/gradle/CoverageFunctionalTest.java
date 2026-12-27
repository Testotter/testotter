package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code testotterCoverage}, {@code testotterBaseline} and {@code testotterImpact} on the {@code
 * refunds} fixture (plan T7.4), with the managed and hand-written tests compiled and run.
 */
class CoverageFunctionalTest {

  private static final String BUILD =
      """
      plugins {
          id("io.github.testotter")
      }

      java {
          toolchain {
              languageVersion = JavaLanguageVersion.of(21)
          }
      }

      dependencies {
          testotterTestImplementation("org.assertj:assertj-core:%2$s")
          testImplementation(platform("org.junit:junit-bom:%1$s"))
          testImplementation("org.junit.jupiter:junit-jupiter")
          testImplementation("org.assertj:assertj-core:%2$s")
          testRuntimeOnly("org.junit.platform:junit-platform-launcher")
      }

      tasks.test {
          useJUnitPlatform()
      }
      """
          .formatted(
              System.getProperty("testotter.junit"), System.getProperty("testotter.assertj"));

  @TempDir Path dir;

  private Path refunds() {
    return FunctionalProjects.fixture("refunds", dir, BUILD);
  }

  @Test
  void checkWritesTheCoverageReports() {
    final Path project = refunds();

    final BuildResult result = FunctionalProjects.runner(project, "check").build();

    assertThat(result.task(":testotterCoverage").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(result.task(":testotterIntegrationTest")).isNull();
    assertThat(result.getOutput()).contains("Testotter coverage: 2 clause(s)");
    final Path reports = project.resolve("build/testotter/coverage");
    assertThat(reports.resolve("coverage.json")).exists();
    assertThat(reports.resolve("cobertura.xml")).exists();
    assertThat(reports.resolve("html/index.html")).exists();
  }

  @Test
  void theBaselineTaskWritesTheFileAndCheckPassesAfterwards() throws IOException {
    final Path project = refunds();
    final Path baseline = project.resolve("testotter/baseline.json");
    Files.delete(baseline);

    final BuildResult before = FunctionalProjects.runner(project, "check").buildAndFail();
    final BuildResult written = FunctionalProjects.runner(project, "testotterBaseline").build();
    final BuildResult after = FunctionalProjects.runner(project, "check").build();

    assertThat(before.getOutput()).contains("ORPHAN_NEW");
    assertThat(written.getOutput())
        .contains("Testotter baseline: testotter/baseline.json has 1 test(s), 1 added, 0 removed");
    assertThat(FunctionalProjects.read(baseline))
        .contains("com.acme.LegacyRefundTest#zeroAmountRefundsNothing");
    assertThat(after.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
  }

  @Test
  void impactListsTheClausesWithChangedInputs() {
    final Path project = refunds();
    final Path steering = project.resolve("testotter/steering/assertj.md");
    FunctionalProjects.write(
        steering,
        FunctionalProjects.read(steering).replace("for all assertions.", "for every assertion."));

    final BuildResult result = FunctionalProjects.runner(project, "testotterImpact").build();
    // The fixture locks store placeholder component hashes, so every component counts as changed.

    assertThat(result.getOutput())
        .contains("specs/refund.md REFUND-001: steering, subject, support\n")
        .contains("specs/refund.md REFUND-002: steering, subject, support\n")
        .contains("Testotter impact: 2 clause(s)");
  }
}
