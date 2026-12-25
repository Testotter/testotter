package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatterError;
import io.github.testotter.core.spec.MarkerError;
import io.github.testotter.core.spec.ParsedSpec;
import java.util.Set;

/**
 * TOL013: invalid front matter or an unknown marker, unless a more specific rule reports it (TOL005
 * {@code subject}, TOL006 {@code driver}, TOL007 {@code renamed-from}, TOL020 {@code pending}).
 */
final class Tol013InvalidSyntax extends SpecRule {

  private static final Set<String> KEYS_OF_OTHER_RULES = Set.of("subject", "driver");
  private static final Set<String> MARKERS_OF_OTHER_RULES =
      Set.of(Tol007UnknownRenameSource.MARKER, Tol020InvalidPending.MARKER);

  Tol013InvalidSyntax() {
    super("TOL013", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final FrontMatterError error : SpecFacts.frontMatterErrors(spec)) {
      if (!KEYS_OF_OTHER_RULES.contains(error.key()) && !SpecFacts.isPendingKey(error.key())) {
        report.at(error.line(), error.message());
      }
    }
    for (final MarkerError error : spec.markerErrors()) {
      if (!MARKERS_OF_OTHER_RULES.contains(error.marker())) {
        report.at(error.line(), error.message());
      }
    }
  }
}
