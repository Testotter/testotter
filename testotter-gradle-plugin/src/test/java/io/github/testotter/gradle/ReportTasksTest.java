package io.github.testotter.gradle;

import static io.github.testotter.gradle.PluginFixtures.dsl;
import static io.github.testotter.gradle.PluginFixtures.project;
import static io.github.testotter.gradle.PluginFixtures.read;
import static io.github.testotter.gradle.PluginFixtures.refunds;
import static io.github.testotter.gradle.PluginFixtures.write;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.ImpactOptions;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code testotterCoverage}, {@code testotterBaseline} and {@code testotterImpact} (§16.4). */
class ReportTasksTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  private static <T extends Task> T task(
      final Project project, final String name, final Class<T> type) {
    return type.cast(project.getTasks().getByName(name));
  }

  private static TestotterCoverageTask coverage(final Project project) {
    return task(project, TestotterCheckTasks.COVERAGE_TASK, TestotterCoverageTask.class);
  }

  @Test
  void coverageIsPartOfCheckAfterTheTestTasks() {
    final Project project = project(dir);
    final Task check = project.getTasks().getByName("check");

    assertThat(check.getTaskDependencies().getDependencies(check))
        .extracting(Task::getName)
        .contains("testotterCoverage");
    assertThat(coverage(project).getMustRunAfter().getDependencies(coverage(project)))
        .extracting(Task::getName)
        .containsExactlyInAnyOrder(
            "testotterTest",
            "testotterIntegrationTest",
            "testotterPendingTest",
            "testotterGenerate");
    assertThat(coverage(project).getTaskDependencies().getDependencies(coverage(project)))
        .extracting(Task::getName)
        .doesNotContain("testotterPendingTest");
  }

  @Test
  void withPendingCoverageDependsOnThePendingTests() {
    final Project project = project(dir);
    dsl(project).getVerify().getPending().getEnabled().set(true);

    assertThat(coverage(project).getTaskDependencies().getDependencies(coverage(project)))
        .extracting(Task::getName)
        .contains("testotterPendingTest");
    assertThat(coverage(project).getEvaluationDate().isPresent()).isTrue();
  }

  @Test
  void coverageReadsTheReportDirectoriesThatExist() throws IOException {
    final Project project = refunds(dir);
    Files.createDirectories(dir.resolve("build/testotter/test-results/testotterIntegrationTest"));

    coverage(project).coverage();

    assertThat(read(dir.resolve("build/testotter/coverage/coverage.json")))
        .contains("\"id\" : \"REFUND-001\"");
    assertThat(dir.resolve("build/testotter/coverage/cobertura.xml")).exists();
    assertThat(coverage(project).getReportDir().get().getAsFile())
        .isEqualTo(dir.resolve("build/testotter/coverage").toFile());
  }

  @Test
  void aBreachedThresholdFails() {
    final Project project = refunds(dir);
    dsl(project).getCoverage().getMinPassing().set(1.0);

    assertThatThrownBy(() -> coverage(project).coverage())
        .isInstanceOf(TestotterVerificationException.class)
        .hasMessageStartingWith("Testotter coverage: 2 clause(s), ")
        .hasMessageContaining("\n  passing 0.00, strong 0.00")
        .hasMessageEndingWith("\n  below threshold coverage.minPassing: 0.00 < 1.00");
  }

  @Test
  void baselineWritesTheFile() throws IOException {
    final Project project = refunds(dir);
    Files.delete(dir.resolve("testotter/baseline.json"));

    task(project, TestotterCheckTasks.BASELINE_TASK, TestotterBaselineTask.class).baseline();

    assertThat(read(dir.resolve("testotter/baseline.json")))
        .contains("com.acme.LegacyRefundTest#zeroAmountRefundsNothing");
  }

  @Test
  void impactListsTheClausesByCause() {
    final Project project = refunds(dir);
    final Path steering = dir.resolve("testotter/steering/assertj.md");
    write(steering, read(steering).replace("for all assertions.", "for every assertion."));
    final TestotterImpactTask impact =
        task(project, TestotterCheckTasks.IMPACT_TASK, TestotterImpactTask.class);

    impact.impact();

    assertThat(TestotterImpactTask.text(impact.run(engine -> engine.impact(new ImpactOptions()))))
        .isEqualTo(
            """
            specs/refund.md REFUND-001: steering, subject, support
            specs/refund.md REFUND-002: steering, subject, support
            Testotter impact: 2 clause(s)\
            """);
  }
}
