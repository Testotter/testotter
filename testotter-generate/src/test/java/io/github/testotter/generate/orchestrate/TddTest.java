package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.GOOD;
import static io.github.testotter.generate.orchestrate.Answers.SPEC;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static io.github.testotter.generate.orchestrate.Answers.source;
import static io.github.testotter.generate.orchestrate.Results.detail;
import static io.github.testotter.generate.orchestrate.Results.statuses;
import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** TDD mode: red tests for pending clauses only (plan T9.6, LLD §10.5). */
class TddTest {

  /** REFUND-002's test expects a refund after the window, which the service does not give. */
  private static final String SECOND_RED =
      source(
          "assertThat(service.refund(Orders.amount(\"10.00\"), 10))"
              + ".isEqualByComparingTo(\"10.00\");",
          "assertThat(service.refund(Orders.amount(\"10.00\"), 31))"
              + ".isEqualByComparingTo(\"10.00\");");

  @TempDir Path dir;

  private LoopFixture pending(final LoopFixture fixture) {
    fixture.edit(
        SPEC,
        "- Then nothing is refunded",
        "- Then nothing is refunded\n<!-- testotter:pending ticket=PAY-1 until=2027-01-31 -->");
    fixture.config.put("verify.pending.enabled", "true");
    return fixture;
  }

  @Test
  void tddModeAcceptsARedTestOnlyForThePendingClause() {
    final LoopFixture fixture = pending(new LoopFixture(dir)).script(BOTH, 1, okAnswer(SECOND_RED));

    final OrchestrationResult result = fixture.run(Answers.request(true, false));

    assertThat(statuses(result)).containsExactly("REFUND-001 ACCEPTED", "REFUND-002 ACCEPTED");
    assertThat(result.units().get(0).accepted().orElseThrow().outcomes())
        .extracting(outcome -> outcome.status().name())
        .containsExactly("PASSED", "FAILED");
  }

  @Test
  void withoutTddAPendingClauseIsSkippedAndARedTestIsRetried() {
    final LoopFixture fixture =
        pending(new LoopFixture(dir))
            .script("REFUND-001", 1, okAnswer(source("assertThat(1).isZero();", "x();"), false))
            .script("REFUND-001", 2, okAnswer(SECOND_RED, false));

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsExactly("REFUND-001 ACCEPTED", "REFUND-002 SKIPPED");
    assertThat(fixture.gate.outcomes()).containsExactly("retry", "accepted");
  }

  @Test
  void aPendingClauseWhoseTestAlreadyPassesFailsWithoutARetry() {
    final LoopFixture fixture = pending(new LoopFixture(dir)).script(BOTH, 1, okAnswer(GOOD));

    final OrchestrationResult result = fixture.run(Answers.request(true, false));

    assertThat(statuses(result)).containsExactly("REFUND-001 FAILED", "REFUND-002 FAILED");
    assertThat(detail(result, 1))
        .isEqualTo("the pending clause already passes; remove its pending marker");
    assertThat(detail(result, 0)).isEqualTo("not written: REFUND-002 failed");
    assertThat(fixture.gate.outcomes()).containsExactly("failed");
    assertThat(result.units().get(0).accepted()).isEmpty();
  }

  @Test
  void aSkippedRedTestIsRetriedWithFeedback() {
    final String skipped =
        source(
            "assertThat(service.refund(Orders.amount(\"10.00\"), 10))"
                + ".isEqualByComparingTo(\"10.00\");",
            "assertThat(1).isOne(); throw new org.opentest4j.TestAbortedException(\"later\");");
    final LoopFixture fixture =
        pending(new LoopFixture(dir))
            .script(BOTH, 1, okAnswer(skipped))
            .script(BOTH, 2, okAnswer(SECOND_RED));

    final OrchestrationResult result = fixture.run(Answers.request(true, false));

    assertThat(statuses(result)).containsExactly("REFUND-001 ACCEPTED", "REFUND-002 ACCEPTED");
    assertThat(fixture.gate.outcomes()).containsExactly("retry", "accepted");
    assertThat(fixture.agents.userPrompts().get(1))
        .contains("was skipped, but the pending clause REFUND-002 needs a test");
  }
}
