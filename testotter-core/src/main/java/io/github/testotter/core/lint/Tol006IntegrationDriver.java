package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatter;
import io.github.testotter.core.spec.FrontMatterError;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Level;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * TOL006: an integration spec without driver, with an unknown driver, probe or fixtures class, or
 * with a probe or fixtures class listed more than once.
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
    checkNames(
        frontMatter.probes(),
        "probe",
        SpecFacts.keyLine(frontMatter, "probes"),
        context.symbols()::probeExists,
        report);
    checkNames(
        frontMatter.fixtures(),
        "fixtures",
        SpecFacts.keyLine(frontMatter, "fixtures"),
        context.symbols()::fixturesExists,
        report);
  }

  /** Reports each name listed more than once, once, and each unknown name at the key's line. */
  private static void checkNames(
      final List<String> names,
      final String kind,
      final int line,
      final Predicate<String> exists,
      final Reporter report) {
    final Set<String> listed = new HashSet<>();
    final Set<String> repeated = new HashSet<>();
    for (final String name : names) {
      if (!listed.add(name)) {
        if (repeated.add(name)) {
          report.at(line, kind + " " + name + " is listed more than once");
        }
      } else if (!exists.test(name)) {
        report.at(line, "unknown " + kind + ": " + name);
      }
    }
  }
}
