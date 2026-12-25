package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.UnidentifiedHeading;

/** TOL001: a level-2 heading without clause ID. */
final class Tol001HeadingWithoutId extends SpecRule {

  Tol001HeadingWithoutId() {
    super("TOL001", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final UnidentifiedHeading heading : spec.unidentifiedHeadings()) {
      report.at(
          heading.line(),
          "level-2 heading without clause ID: '"
              + heading.text()
              + "' (expected '## PREFIX-NNN Title')");
    }
  }
}
