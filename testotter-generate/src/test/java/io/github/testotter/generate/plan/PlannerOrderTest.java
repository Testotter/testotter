package io.github.testotter.generate.plan;

import static io.github.testotter.generate.plan.PlanProject.REFUND;
import static io.github.testotter.generate.plan.PlanProject.targets;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The planner orders its output deterministically and finds the existing class. */
class PlannerOrderTest {
  @Test
  void orderIsBySpecPathThenClauseId() {
    final PlanProject project = new PlanProject();
    project.spec("specs/z.md").missing("ZED-002").missing("ZED-001");
    project.spec("specs/a/b.md").testEdited("BEE-002").missing("BEE-003").missing("BEE-001");
    project.spec("specs/a.md").inSync("AAA-001");
    project.spec("specs/a/a.md").testEdited("AYE-001");

    final Plan plan = project.plan();

    assertThat(plan.units())
        .extracting(GenerationUnit::specPath)
        .containsExactly("specs/a/b.md", "specs/z.md");
    assertThat(targets(plan.units().get(0))).containsExactly("BEE-001", "BEE-003");
    assertThat(targets(plan.units().get(1))).containsExactly("ZED-001", "ZED-002");
    assertThat(plan.skipped())
        .extracting(ClauseResult::specPath, skip -> skip.clause().value())
        .containsExactly(tuple("specs/a/a.md", "AYE-001"), tuple("specs/a/b.md", "BEE-002"));
    assertThat(project.plan()).isEqualTo(plan);
  }

  @Test
  void removalsAreOrderedByClauseThenTest() {
    final PlanProject project = new PlanProject();
    final PlanSpec spec = project.spec(REFUND).inSync("REFUND-001");
    spec.test("REFUND-020", "b");
    spec.test("REFUND-020", "a");
    spec.test("REFUND-011", "c");

    final GenerationUnit unit = project.plan().units().get(0);

    assertThat(unit.needsAgent()).isFalse();
    assertThat(unit.removals())
        .extracting(removal -> removal.clause().value() + " " + removal.test().id())
        .containsExactly(
            "REFUND-011 com.acme.RefundSpecTest#c",
            "REFUND-020 com.acme.RefundSpecTest#a",
            "REFUND-020 com.acme.RefundSpecTest#b");
  }

  @Test
  void renamesAreOrderedByNewId() {
    final PlanProject project = new PlanProject();
    project.spec(REFUND).renamed("REFUND-012", "REFUND-002").renamed("REFUND-011", "REFUND-001");

    assertThat(project.plan().units().get(0).renames())
        .extracting(rename -> rename.to().value())
        .containsExactly("REFUND-011", "REFUND-012");
  }

  @Test
  void existingClassIsTheLockedClassElseTheFirstElseNone() {
    final PlanProject project = new PlanProject();
    final PlanSpec locked = project.spec("specs/locked.md");
    locked.test("com.acme.FirstSpecTest", "LOCK-009", "a", Optional.empty());
    locked.missing("LOCK-001").lock("LOCK-002", locked.test("LOCK-002", "b"));
    locked.clause("LOCK-002", Optional.empty(), Optional.empty());
    final PlanSpec unlocked = project.spec("specs/unlocked.md").missing("FREE-001");
    unlocked.lockedClass = "com.acme.GoneSpecTest";
    unlocked.test("com.acme.Other$Nested", "FREE-009", "c", Optional.empty());
    project.spec("specs/fresh.md").missing("NEW-001");
    project.tests.add(
        new DiscoveredTest(
            "com.acme.HandWrittenTest#a",
            PlanProject.DIR.resolve("src/test/java/com/acme/HandWrittenTest.java"),
            new SourceRange(1, 2),
            false,
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty()));

    final Plan plan = project.plan();

    assertThat(plan.units())
        .extracting(GenerationUnit::specPath, GenerationUnit::existingClass)
        .containsExactly(
            tuple("specs/fresh.md", Optional.empty()),
            tuple("specs/locked.md", Optional.of(locked.file(locked.testClass))),
            tuple("specs/unlocked.md", Optional.of(unlocked.file("com.acme.Other$Nested"))));
  }
}
