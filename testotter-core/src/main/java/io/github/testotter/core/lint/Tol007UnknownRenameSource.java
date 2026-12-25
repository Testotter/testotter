package io.github.testotter.core.lint;

import io.github.testotter.core.spec.MarkerError;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.util.HashSet;
import java.util.Set;

/**
 * TOL007: a {@code renamed-from} marker that is malformed or names an ID that is neither a lock key
 * nor in any lock entry's {@code previousIds} (§12.5).
 */
final class Tol007UnknownRenameSource extends SpecRule {

  static final String MARKER = "renamed-from";

  Tol007UnknownRenameSource() {
    super("TOL007", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final MarkerError error : spec.markerErrors()) {
      if (MARKER.equals(error.marker())) {
        report.at(error.line(), error.message());
      }
    }
    final Set<ClauseId> keys = context.locks().keys(spec.path());
    final Set<ClauseId> known = new HashSet<>(keys);
    for (final ClauseId key : keys) {
      known.addAll(context.locks().previousIds(spec.path(), key));
    }
    for (final Clause clause : spec.clauses()) {
      clause
          .renamedFrom()
          .filter(old -> !known.contains(old))
          .ifPresent(old ->
              report.at(
                  SpecFacts.markerLine(spec, clause, MARKER),
                  "renamed-from " + old + " is not in the lock file of this spec"));
    }
  }
}
