package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.cli.TestotterCli;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.file.Path;
import java.time.Clock;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code testotterLint} and {@code testotterVerify} on the {@code refunds} fixture (plan T7.3):
 * outcomes, incremental builds, the build cache and the pending evaluation date.
 */
class VerifyFunctionalTest {

  private static final String PLUGIN =
      """
      plugins {
          id("io.github.testotter")
      }
      """;

  private static final String PENDING =
      PLUGIN
          + """
          testotter {
              verify {
                  pending {
                      enabled = true
                  }
              }
          }
          """;

  private static final String LINT = ":testotterLint";
  private static final String VERIFY = ":testotterVerify";
  private static final String CACHE = "--build-cache";
  private static final String DATE = "-Ptestotter.evaluationDate=";

  @TempDir Path dir;

  private Path refunds(final String buildScript) {
    return FunctionalProjects.fixture("refunds", dir, buildScript);
  }

  private static BuildResult build(final Path project, final String... args) {
    return FunctionalProjects.runner(project, args).build();
  }

  private static TaskOutcome outcome(final BuildResult result, final String task) {
    return result.task(task).getOutcome();
  }

  @Test
  void anInSyncProjectPassesIsUpToDateAndComesFromTheCacheAfterClean() {
    final Path project = refunds(PLUGIN);

    final BuildResult first = build(project, "testotterLint", "testotterVerify", CACHE);
    final BuildResult second = build(project, "testotterLint", "testotterVerify", CACHE);
    final BuildResult third = build(project, "clean", "testotterLint", "testotterVerify", CACHE);

    assertThat(outcome(first, LINT)).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(outcome(first, VERIFY)).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(outcome(second, LINT)).isEqualTo(TaskOutcome.UP_TO_DATE);
    assertThat(outcome(second, VERIFY)).isEqualTo(TaskOutcome.UP_TO_DATE);
    assertThat(outcome(third, LINT)).isEqualTo(TaskOutcome.FROM_CACHE);
    assertThat(outcome(third, VERIFY)).isEqualTo(TaskOutcome.FROM_CACHE);
    assertThat(project.resolve("build/testotter/lint/lint.json")).exists();
    assertThat(FunctionalProjects.read(project.resolve("build/testotter/verify/verify.json")))
        .contains("\"failed\" : false");
  }

  @Test
  void checkRunsLintAndVerify() {
    final BuildResult result = build(refunds(PLUGIN), "check", "--dry-run");

    assertThat(result.getOutput()).contains(LINT + " SKIPPED").contains(VERIFY + " SKIPPED");
  }

  @Test
  void anEditedManagedTestFailsWithTheHint() {
    final Path project = refunds(PLUGIN);
    final Path test = project.resolve("src/testotterTest/java/com/acme/RefundSpecTest.java");
    FunctionalProjects.write(
        test,
        FunctionalProjects.read(test)
            .replace(
                "refund(Orders.amount(\"10.00\"), 10)", "refund(Orders.amount(\"10.00\"), 11)"));

    final BuildResult result = FunctionalProjects.runner(project, "testotterVerify").buildAndFail();

    assertThat(outcome(result, VERIFY)).isEqualTo(TaskOutcome.FAILED);
    assertThat(result.getOutput())
        .contains("Testotter: 1 problem, 1 warning")
        .contains("TEST_EDITED      RefundSpecTest#fullRefundInsideTheWindow (REFUND-001)")
        .contains(
            "→ change specs/refund.md, steering, or support code; then ./gradlew"
                + " testotterGenerate");
  }

  @Test
  void movingTheEvaluationDatePastUntilReExecutesAndFails() {
    final Path project = refunds(PENDING);
    final Path spec = project.resolve("specs/refund.md");
    FunctionalProjects.write(
        spec,
        FunctionalProjects.read(spec)
            + """

            ## REFUND-003 Partial refund
            <!-- testotter:pending ticket=PAY-1 until=2027-01-31 -->
            - Given an order paid 5 days ago
            - When half the amount is refunded
            - Then half the amount is refunded
            """);

    final BuildResult before = build(project, "testotterVerify", CACHE, DATE + "2027-01-31");
    final BuildResult again = build(project, "testotterVerify", CACHE, DATE + "2027-01-31");
    final BuildResult after =
        FunctionalProjects.runner(project, "testotterVerify", CACHE, DATE + "2027-02-01")
            .buildAndFail();

    assertThat(outcome(before, VERIFY)).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(outcome(again, VERIFY)).isEqualTo(TaskOutcome.UP_TO_DATE);
    assertThat(outcome(after, VERIFY)).isEqualTo(TaskOutcome.FAILED);
    assertThat(after.getOutput()).contains("PENDING").contains("REFUND-003");
  }

  @Test
  void withPendingDisabledTheDateIsNoInput() {
    final Path project = refunds(PLUGIN);

    build(project, "testotterVerify", DATE + "2027-01-31");
    final BuildResult later = build(project, "testotterVerify", DATE + "2099-12-31");

    assertThat(outcome(later, VERIFY)).isEqualTo(TaskOutcome.UP_TO_DATE);
  }

  @Test
  void theReportIsTheOneOfTheCli() {
    final Path project = refunds(PLUGIN);
    build(project, "testotterVerify");
    final String gradle =
        FunctionalProjects.read(project.resolve("build/testotter/verify/verify.json"));

    final StringWriter out = new StringWriter();
    final int exit =
        new TestotterCli(Clock.systemUTC(), project)
            .execute(
                new String[] {"verify", "--format", "json"},
                new PrintWriter(out),
                new PrintWriter(new StringWriter()));

    assertThat(exit).isZero();
    assertThat(out.toString()).isEqualTo(gradle);
  }
}
