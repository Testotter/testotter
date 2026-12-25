package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;

/** TOL012: a {@code renamed-from} marker whose migration is complete (§12.5). */
final class Tol012CompletedRename extends SpecRule {

  Tol012CompletedRename() {
    super("TOL012", Severity.WARN);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final Clause clause : spec.clauses()) {
      clause
          .renamedFrom()
          .filter(old -> context.locks().previousIds(spec.path(), clause.id()).contains(old))
          .ifPresent(old ->
              report.at(
                  SpecFacts.markerLine(spec, clause, Tol007UnknownRenameSource.MARKER),
                  "rename from " + old + " is complete; remove the renamed-from marker"));
    }
  }
}
