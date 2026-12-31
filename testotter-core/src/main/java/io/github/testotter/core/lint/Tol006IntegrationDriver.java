package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatter;
import io.github.testotter.core.spec.FrontMatterError;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Level;
import java.util.HashSet;
import java.util.Set;

/**
 * TOL006: an integration spec without driver, with an unknown driver or probe, or with a probe
 * listed more than once.
 */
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
    final int probesLine = SpecFacts.keyLine(frontMatter, "probes");
    final Set<String> listed = new HashSet<>();
    final Set<String> repeated = new HashSet<>();
    for (final String probe : frontMatter.probes()) {
      if (!listed.add(probe)) {
        if (repeated.add(probe)) {
          report.at(probesLine, "probe " + probe + " is listed more than once");
        }
      } else if (!context.symbols().probeExists(probe)) {
        report.at(probesLine, "unknown probe: " + probe);
      }
    }
  }
}
