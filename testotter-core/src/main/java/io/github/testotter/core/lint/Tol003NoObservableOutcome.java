package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.StepKind;

/** TOL003: a clause with no {@code Then} step and no example table. */
final class Tol003NoObservableOutcome extends SpecRule {

  Tol003NoObservableOutcome() {
    super("TOL003", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final Clause clause : spec.clauses()) {
      final boolean then = clause.steps().stream().anyMatch(step -> step.kind() == StepKind.THEN);
      if (!then && clause.table().isEmpty()) {
        report.at(
            clause.range().startLine(),
            "clause " + clause.id() + " has no Then step and no example table");
      }
    }
  }
}
