package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import java.util.HashMap;
import java.util.Map;

/**
 * TOL016: two clauses of a spec whose titles give the same test method name (LLD §6, §9.1, T10.10).
 */
final class Tol016DuplicateMethodName extends SpecRule {

  Tol016DuplicateMethodName() {
    super("TOL016", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    spec.spec().ifPresent(valid -> check(valid, context.testMethods().names(valid), report));
  }

  private static void check(
      final Spec spec, final Map<ClauseId, String> names, final Reporter report) {
    final Map<String, Clause> first = new HashMap<>();
    for (final Clause clause : spec.clauses()) {
      final String name = names.get(clause.id());
      if (name == null) {
        continue;
      }
      final Clause earlier = first.putIfAbsent(name, clause);
      if (earlier != null && !earlier.id().equals(clause.id())) {
        report.at(
            clause.range().startLine(),
            "test method name "
                + name
                + " of "
                + clause.id()
                + " is also the name of "
                + earlier.id()
                + " (line "
                + earlier.range().startLine()
                + "); give the clauses different titles");
      }
    }
  }
}
