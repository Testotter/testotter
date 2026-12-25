package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;

/** TOL011: a spec {@code steering:} entry that no steering layer defines. */
final class Tol011UnknownSteering extends SpecRule {

  Tol011UnknownSteering() {
    super("TOL011", Severity.ERROR);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    SpecFacts.frontMatter(spec)
        .ifPresent(frontMatter -> {
          for (final String id : frontMatter.steering()) {
            if (!context.steering().isDefined(id)) {
              report.at(
                  SpecFacts.keyLine(frontMatter, "steering"), "unknown steering rule set: " + id);
            }
          }
        });
  }
}
