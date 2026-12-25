package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatterError;
import io.github.testotter.core.spec.MarkerError;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;

/**
 * TOL020 (spec part): front matter {@code pending} or a pending marker with an empty ticket or an
 * invalid {@code until} date. The {@code @TestotterExempt} and {@code @TestotterPending} checks on
 * test code belong to the language adapter.
 */
final class Tol020InvalidPending extends SpecRule {

  static final String MARKER = "pending";
  private static final String EMPTY_TICKET = "pending needs a non-empty ticket";

  Tol020InvalidPending() {
    super("TOL020", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final FrontMatterError error : SpecFacts.frontMatterErrors(spec)) {
      if (SpecFacts.isPendingKey(error.key())) {
        report.at(error.line(), error.message());
      }
    }
    SpecFacts.frontMatter(spec)
        .filter(frontMatter -> frontMatter.pending().filter(p -> p.ticket().isBlank()).isPresent())
        .ifPresent(frontMatter -> report.at(SpecFacts.keyLine(frontMatter, MARKER), EMPTY_TICKET));
    for (final MarkerError error : spec.markerErrors()) {
      if (MARKER.equals(error.marker())) {
        report.at(error.line(), error.message());
      }
    }
    for (final Clause clause : spec.clauses()) {
      if (clause.pending().filter(pending -> pending.ticket().isBlank()).isPresent()) {
        report.at(SpecFacts.markerLine(spec, clause, MARKER), EMPTY_TICKET);
      }
    }
  }
}
