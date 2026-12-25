package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.UnknownKey;

/** TOL010: an unknown front matter key. */
final class Tol010UnknownFrontMatterKey extends SpecRule {

  Tol010UnknownFrontMatterKey() {
    super("TOL010", Severity.WARN);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    SpecFacts.frontMatter(spec)
        .ifPresent(frontMatter -> {
          for (final UnknownKey key : frontMatter.unknownKeys()) {
            report.at(key.line(), "unknown front matter key '" + key.key() + "'");
          }
        });
  }
}
