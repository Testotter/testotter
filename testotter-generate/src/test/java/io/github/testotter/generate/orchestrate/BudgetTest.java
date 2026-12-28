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

/** The budget of a run (plan T9.6, LLD §10.8). */
class BudgetTest {

  /** REFUND-002's test expects a refund after the window, which the service does not give. */
  private static final String SECOND_RED =
      source(
          "assertThat(service.refund(Orders.amount(\"10.00\"), 10))"
              + ".isEqualByComparingTo(\"10.00\");",
          "assertThat(service.refund(Orders.amount(\"10.00\"), 31))"
              + ".isEqualByComparingTo(\"10.00\");");

  @TempDir Path dir;

  @Test
  void aTokenBudgetTooSmallForThePromptStopsBeforeTheCall() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));
    fixture.config.put("agent.budget.maxTokens", "100");

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsExactly("REFUND-001 SKIPPED", "REFUND-002 SKIPPED");
    assertThat(detail(result, 0)).isEqualTo("budget: agent.budget.maxTokens 100 would be exceeded");
    assertThat(fixture.agents.requests).isEmpty();
    assertThat(fixture.gate.checks).isEmpty();
  }

  @Test
  void aSpentCostStopsTheRetry() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(SECOND_RED), "1.5");
    fixture.config.put("agent.budget.maxCostUsd", "1");

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly("REFUND-001 FAILED", "REFUND-002 FAILED");
    assertThat(detail(result, 0))
        .startsWith(
            "budget: agent.budget.maxCostUsd 1 reached; "
                + "com.acme.RefundSpecTest#noRefundAfterTheWindow FAILED");
    assertThat(fixture.agents.requests).hasSize(1);
    assertThat(result.usage().costUsd()).isEqualByComparingTo("1.5");
  }

  @Test
  void theClauseLimitCutsTheUnit() {
    final LoopFixture fixture = new LoopFixture(dir).script("REFUND-001", 1, okAnswer(GOOD, false));
    fixture.config.put("agent.budget.maxClauses", "1");

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsExactly("REFUND-001 ACCEPTED", "REFUND-002 SKIPPED");
    assertThat(detail(result, 1)).isEqualTo("budget: agent.budget.maxClauses 1 reached");
    assertThat(result.units().get(0).unit().targets()).hasSize(1);
  }

  @Test
  void aSpentBudgetSkipsTheLaterUnits() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD), "2");
    fixture.config.put("agent.budget.maxCostUsd", "1");
    fixture.write(
        "specs/second.md",
        fixture
            .read(SPEC)
            .replace("testClass: com.acme.RefundSpecTest", "testClass: com.acme.SecondSpecTest")
            .replace("REFUND-", "SECOND-"));

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result))
        .containsExactly(
            "REFUND-001 ACCEPTED",
            "REFUND-002 ACCEPTED",
            "SECOND-001 SKIPPED",
            "SECOND-002 SKIPPED");
    assertThat(detail(result, 2)).isEqualTo("budget: agent.budget.maxCostUsd 1 reached");
  }

  private static void secondSpec(final LoopFixture fixture) {
    fixture.write(
        "specs/second.md",
        fixture
            .read(SPEC)
            .replace("testClass: com.acme.RefundSpecTest", "testClass: com.acme.SecondSpecTest")
            .replace("REFUND-", "SECOND-"));
  }

  @Test
  void aBudgetThatStoppedTheRunSkipsTheLaterUnitsBeforeTheirContext() {
    final LoopFixture fixture = new LoopFixture(dir);
    fixture.config.put("agent.budget.maxTokens", "10");
    secondSpec(fixture);

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result))
        .containsExactly(
            "REFUND-001 SKIPPED", "REFUND-002 SKIPPED", "SECOND-001 SKIPPED", "SECOND-002 SKIPPED");
    assertThat(detail(result, 3)).isEqualTo(detail(result, 0));
    assertThat(result.units().get(1).timings()).isEqualTo(Timings.ZERO);
    assertThat(fixture.agents.requests).isEmpty();
  }

  @Test
  void aUnitWithoutClausesLeftInTheLimitMakesNoCall() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));
    fixture.config.put("agent.budget.maxClauses", "2");
    secondSpec(fixture);

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result))
        .containsExactly(
            "REFUND-001 ACCEPTED",
            "REFUND-002 ACCEPTED",
            "SECOND-001 SKIPPED",
            "SECOND-002 SKIPPED");
    assertThat(detail(result, 2)).isEqualTo("budget: agent.budget.maxClauses 2 reached");
    assertThat(fixture.agents.requests).hasSize(1);
  }
}
