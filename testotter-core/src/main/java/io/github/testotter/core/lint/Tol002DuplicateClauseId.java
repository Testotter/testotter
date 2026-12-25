package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** TOL002: a clause ID used more than once in the module. */
final class Tol002DuplicateClauseId implements LintRule {

  @Override
  public String id() {
    return "TOL002";
  }

  @Override
  public Severity severity() {
    return Severity.ERROR;
  }

  @Override
  public List<LintFinding> check(final SpecSet specs, final LintContext context) {
    final Map<ClauseId, String> first = new HashMap<>();
    final List<LintFinding> findings = new ArrayList<>();
    for (final ParsedSpec spec : specs.specs()) {
      for (final Clause clause : spec.clauses()) {
        final String location = spec.path() + ":" + clause.range().startLine();
        final String earlier = first.putIfAbsent(clause.id(), location);
        if (earlier != null) {
          findings.add(
              new LintFinding(
                  id(),
                  severity(),
                  spec.path(),
                  clause.range().startLine(),
                  "duplicate clause ID " + clause.id() + ", first defined at " + earlier,
                  Optional.empty()));
        }
      }
    }
    return findings;
  }
}
