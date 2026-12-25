package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatter;
import io.github.testotter.core.spec.FrontMatterError;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Level;

/** TOL006: an integration spec without driver, or with an unknown driver or probe. */
final class Tol006IntegrationDriver extends SpecRule {

  private static final String DRIVER = "driver";

  Tol006IntegrationDriver() {
    super("TOL006", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final FrontMatterError error : SpecFacts.frontMatterErrors(spec)) {
      if (DRIVER.equals(error.key())) {
        report.at(error.line(), error.message());
      }
    }
    SpecFacts.frontMatter(spec)
        .filter(frontMatter -> frontMatter.level() == Level.INTEGRATION)
        .ifPresent(frontMatter -> checkReferences(frontMatter, context, report));
  }

  private static void checkReferences(
      final FrontMatter frontMatter, final LintContext context, final Reporter report) {
    frontMatter
        .driver()
        .filter(driver -> !context.symbols().driverExists(driver))
        .ifPresent(driver ->
            report.at(SpecFacts.keyLine(frontMatter, DRIVER), "unknown driver: " + driver));
    for (final String probe : frontMatter.probes()) {
      if (!context.symbols().probeExists(probe)) {
        report.at(SpecFacts.keyLine(frontMatter, "probes"), "unknown probe: " + probe);
      }
    }
  }
}
