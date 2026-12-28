package io.github.testotter.generate.plan;

import static io.github.testotter.generate.plan.PlanProject.REFUND;
import static io.github.testotter.generate.plan.PlanProject.everyState;
import static io.github.testotter.generate.plan.PlanProject.id;
import static io.github.testotter.generate.plan.PlanProject.targets;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The planner selects the documented states and honours --force and --tdd. */
class PlannerSelectionTest {

  @Test
  void selectsExactlyTheDocumentedStates() {
    final Plan plan = everyState().plan();

    assertThat(plan.units()).hasSize(1);
    final GenerationUnit unit = plan.units().get(0);
    assertThat(unit.specPath()).isEqualTo(REFUND);
    assertThat(unit.needsAgent()).isTrue();
    assertThat(unit.targets())
        .extracting(PlannedClause::state)
        .containsExactly(
            VerifyState.MISSING_TEST, VerifyState.SPEC_CHANGED, VerifyState.INPUTS_CHANGED);
    assertThat(targets(unit)).containsExactly("REFUND-002", "REFUND-003", "REFUND-004");
    assertThat(unit.targets().get(0).test()).isEmpty();
    assertThat(unit.targets().get(1).test().orElseThrow().id())
        .isEqualTo("com.acme.RefundSpecTest#clauseREFUND003");
    assertThat(unit.removals()).hasSize(1);
    assertThat(unit.removals().get(0).clause()).isEqualTo(id("REFUND-010"));
    assertThat(unit.removals().get(0).test().id())
        .isEqualTo("com.acme.RefundSpecTest#clauseREFUND010");
    assertThat(unit.renames())
        .containsExactly(new PlannedRename(id("REFUND-099"), id("REFUND-009")));
    assertThat(plan.skipped())
        .extracting(ClauseResult::clause, ClauseResult::status)
        .containsExactly(
            tuple(id("REFUND-005"), ClauseStatus.SKIPPED),
            tuple(id("REFUND-006"), ClauseStatus.SKIPPED),
            tuple(id("REFUND-007"), ClauseStatus.SKIPPED));
    assertThat(plan.skipped())
        .extracting(skip -> skip.detail().orElseThrow())
        .containsExactly(
            "the test was edited by hand; --force regenerates it",
            "several managed tests claim the clause: com.acme.RefundSpecTest#clauseREFUND006A,"
                + " com.acme.RefundSpecTest#clauseREFUND006B",
            "the clause is pending; --tdd generates a failing test for it");
  }

  @Test
  void testEditedIsGeneratedOnlyWithForce() {
    final GenerationUnit unit = everyState().plan(List.of(), List.of(), true, false).units().get(0);

    assertThat(targets(unit))
        .containsExactly("REFUND-002", "REFUND-003", "REFUND-004", "REFUND-005");
    assertThat(unit.targets().get(3).state()).isEqualTo(VerifyState.TEST_EDITED);
    assertThat(unit.targets().get(3).test()).isPresent();
  }

  @Test
  void tddGeneratesPendingClausesWithoutATest() {
    final Plan plan = everyState().plan(List.of(), List.of(), false, true);
    final GenerationUnit unit = plan.units().get(0);

    assertThat(targets(unit))
        .containsExactly("REFUND-002", "REFUND-003", "REFUND-004", "REFUND-007");
    final PlannedClause pending = unit.targets().get(3);
    assertThat(pending.state()).isEqualTo(VerifyState.PENDING);
    assertThat(pending.pending()).contains(PlanProject.PENDING);
    assertThat(plan.skipped())
        .extracting(skip -> skip.clause().value())
        .containsExactly("REFUND-005", "REFUND-006");
  }

  @Test
  void anInSyncProjectHasNoUnits() {
    final PlanProject project = new PlanProject();
    project.spec(REFUND).inSync("REFUND-001").pendingWithTest("REFUND-002");

    final Plan plan = project.plan(List.of(), List.of(), true, true);

    assertThat(plan.units()).isEmpty();
    assertThat(plan.skipped()).isEmpty();
  }
}
