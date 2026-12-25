package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.StepKind;

/** TOL008: a clause with more than 25 steps (prose lines do not count). */
final class Tol008TooManySteps extends SpecRule {

  private static final int MAX_STEPS = 25;

  Tol008TooManySteps() {
    super("TOL008", Severity.WARN);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final Clause clause : spec.clauses()) {
      final long steps = clause.steps().stream().filter(s -> s.kind() != StepKind.PROSE).count();
      if (steps > MAX_STEPS) {
        report.at(
            clause.range().startLine(),
            "clause "
                + clause.id()
                + " has "
                + steps
                + " steps (more than "
                + MAX_STEPS
                + "); split it");
      }
    }
  }
}
