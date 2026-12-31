package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Level;

/**
 * TOL015: an integration spec whose managed test class cannot be named: no {@code testClass} and no
 * {@code generate.integrationPackage}, or a spec directory or file name that gives no valid class
 * name (LLD §9.1).
 */
final class Tol015TestClassName extends SpecRule {

  Tol015TestClassName() {
    super("TOL015", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    SpecFacts.frontMatter(spec)
        .filter(frontMatter -> frontMatter.level() == Level.INTEGRATION)
        .ifPresent(frontMatter ->
            spec.spec()
                .flatMap(context.testClasses()::problem)
                .ifPresent(problem -> report.at(SpecFacts.keyLine(frontMatter, "level"), problem)));
  }
}
