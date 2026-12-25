package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol008Test {

  private final LintRule rule = new Tol008TooManySteps();

  private static String clause(final int steps) {
    return UNIT + "## REFUND-001 Long\nProse does not count.\n" + "And step\n".repeat(steps);
  }

  @Test
  void twentyFiveStepsPass() {
    assertThat(lint(rule, spec(clause(25)))).isEmpty();
  }

  @Test
  void reportsMoreThanTwentyFiveSteps() {
    assertThat(lint(rule, spec(clause(26))))
        .extracting(LintFinding::line, LintFinding::severity, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                6, Severity.WARN, "clause REFUND-001 has 26 steps (more than 25); split it"));
  }
}
