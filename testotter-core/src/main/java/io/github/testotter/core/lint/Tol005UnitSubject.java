package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatter;
import io.github.testotter.core.spec.FrontMatterError;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Level;

/** TOL005: a unit spec without {@code subject}, or whose subject class does not exist. */
final class Tol005UnitSubject extends SpecRule {

  private static final String KEY = "subject";

  Tol005UnitSubject() {
    super("TOL005", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final FrontMatterError error : SpecFacts.frontMatterErrors(spec)) {
      if (KEY.equals(error.key())) {
        report.at(error.line(), error.message());
      }
    }
    SpecFacts.frontMatter(spec)
        .filter(frontMatter -> frontMatter.level() == Level.UNIT)
        .ifPresent(frontMatter -> checkSubject(frontMatter, context, report));
  }

  private static void checkSubject(
      final FrontMatter frontMatter, final LintContext context, final Reporter report) {
    frontMatter
        .subject()
        .filter(subject -> !context.symbols().classExists(subject))
        .ifPresent(subject ->
            report.at(SpecFacts.keyLine(frontMatter, KEY), "subject class not found: " + subject));
  }
}
