package io.github.testotter.generate.plan;

import static io.github.testotter.generate.plan.PlanProject.REFUND;
import static io.github.testotter.generate.plan.PlanProject.everyState;
import static io.github.testotter.generate.plan.PlanProject.id;
import static io.github.testotter.generate.plan.PlanProject.targets;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.generate.ClauseResult;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The planner applies --spec and --clause and rejects unknown entries. */
class PlannerFilterTest {
  @Test
  void specFilterSelectsOnlyTheNamedSpecs() {
    final PlanProject project = new PlanProject();
    project.spec("specs/a.md").missing("AAA-001");
    project.spec("specs/b.md").missing("BEE-001").testEdited("BEE-002");
    project.spec("specs/c.md").missing("CEE-001");

    final Plan plan = project.plan(List.of("specs/c.md", "specs/b.md"), List.of(), false, false);

    assertThat(plan.units())
        .extracting(GenerationUnit::specPath)
        .containsExactly("specs/b.md", "specs/c.md");
    assertThat(plan.skipped()).extracting(ClauseResult::specPath).containsExactly("specs/b.md");
  }

  @Test
  void clauseFilterAppliesToTargetsSkipsRemovalsAndRenames() {
    final PlanProject project = everyState();

    final GenerationUnit targetOnly =
        project.plan(List.of(), List.of(id("REFUND-003")), false, false).units().get(0);
    final Plan skipOnly = project.plan(List.of(), List.of(id("REFUND-005")), false, false);
    final GenerationUnit removalOnly =
        project.plan(List.of(), List.of(id("REFUND-010")), false, false).units().get(0);
    final GenerationUnit renameByOld =
        project.plan(List.of(), List.of(id("REFUND-099")), false, false).units().get(0);
    final GenerationUnit renameByNew =
        project.plan(List.of(), List.of(id("REFUND-009")), false, false).units().get(0);

    assertThat(targets(targetOnly)).containsExactly("REFUND-003");
    assertThat(targetOnly.removals()).isEmpty();
    assertThat(targetOnly.renames()).isEmpty();
    assertThat(skipOnly.units()).isEmpty();
    assertThat(skipOnly.skipped())
        .extracting(skip -> skip.clause().value())
        .containsExactly("REFUND-005");
    assertThat(removalOnly.targets()).isEmpty();
    assertThat(removalOnly.removals()).hasSize(1);
    assertThat(renameByOld.renames()).hasSize(1);
    assertThat(renameByOld.targets()).isEmpty();
    assertThat(renameByNew.renames()).hasSize(1);
  }

  @Test
  void unknownFilterEntriesFailWithToe901() {
    final PlanProject project = everyState();
    project.spec("specs/other.md").missing("OTHER-001");

    final TestotterException spec =
        catchToe(() -> project.plan(List.of("specs/nope.md"), List.of(), false, false));
    final TestotterException clause =
        catchToe(() -> project.plan(List.of(), List.of(id("REFUND-777")), false, false));
    final TestotterException otherSpec =
        catchToe(() -> project.plan(List.of(REFUND), List.of(id("OTHER-001")), false, false));

    assertThat(spec.code()).isEqualTo("TOE-901");
    assertThat(spec)
        .hasMessage("--spec specs/nope.md is not a spec of the project, or it does not parse");
    assertThat(spec.hint()).contains("--spec");
    assertThat(clause).hasMessage("--clause REFUND-777 is not a clause of the selected specs");
    assertThat(otherSpec.code()).isEqualTo("TOE-901");
    assertThat(
            catchToe(() ->
                project.plan(List.of("specs/other.md"), List.of(id("REFUND-010")), false, false)))
        .hasMessage("--clause REFUND-010 is not a clause of the selected specs");
  }

  private static TestotterException catchToe(final Runnable call) {
    final Throwable thrown = catchThrowable(call::run);
    assertThat(thrown).isInstanceOf(TestotterException.class);
    return (TestotterException) thrown;
  }
}
