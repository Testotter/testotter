package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.Step;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * TOL004: a vague timing word ({@code quickly}, {@code soon}, {@code eventually}) without a bound.
 */
final class Tol004VagueTiming extends SpecRule {

  private static final Pattern VAGUE =
      Pattern.compile("\\b(quickly|soon|eventually)\\b", Pattern.CASE_INSENSITIVE);
  private static final Pattern BOUND =
      Pattern.compile(
          "\\b\\d+(?:\\.\\d+)?\\s*(?:ms|milliseconds?|s|secs?|seconds?|mins?|minutes?|h|hours?|days?)\\b",
          Pattern.CASE_INSENSITIVE);

  Tol004VagueTiming() {
    super("TOL004", Severity.WARN);
  }

  @Override
  void check(final ParsedSpec spec, final LintContext context, final Reporter report) {
    for (final Clause clause : spec.clauses()) {
      for (final Step step : clause.steps()) {
        final Matcher vague = VAGUE.matcher(step.text());
        if (vague.find() && !BOUND.matcher(step.text()).find()) {
          report.at(
              step.line(),
              "'" + vague.group(1) + "' without a bound; state a limit, e.g. 'within 10 seconds'");
        }
      }
    }
  }
}
