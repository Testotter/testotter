package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatter;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Level;
import java.util.List;
import java.util.Locale;

/**
 * TOL014: a front matter key that has no effect at the spec's level: {@code driver}, {@code probes}
 * and {@code fixtures} on a unit spec, {@code subject} and {@code contextBodies} on an integration
 * spec.
 */
final class Tol014IneffectiveKey extends SpecRule {

  private static final List<String> UNIT_ONLY = List.of("subject", "contextBodies");
  private static final List<String> INTEGRATION_ONLY = List.of("driver", "probes", "fixtures");

  Tol014IneffectiveKey() {
    super("TOL014", Severity.WARN);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    SpecFacts.frontMatter(spec).ifPresent(frontMatter -> check(frontMatter, report));
  }

  private static void check(final FrontMatter frontMatter, final Reporter report) {
    final List<String> ineffective =
        frontMatter.level() == Level.UNIT ? INTEGRATION_ONLY : UNIT_ONLY;
    final String level = frontMatter.level().name().toLowerCase(Locale.ROOT);
    frontMatter
        .keyLines()
        .forEach((key, line) -> {
          if (ineffective.contains(key)) {
            report.at(line, "'" + key + "' has no effect on " + level + " specs");
          }
        });
  }
}
