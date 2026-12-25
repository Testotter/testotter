package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol004Test {

  private final LintRule rule = new Tol004VagueTiming();

  @Test
  void boundedOrPreciseTimingPasses() {
    assertThat(
            lint(
                rule,
                spec(
                    UNIT
                        + "## REFUND-001 Event\nWhen paid\nThen an event eventually appears within 10 seconds\n"
                        + "And it is sent soon, at most 500 ms later\nAnd the eventuality is logged\n")))
        .isEmpty();
  }

  @Test
  void reportsVagueTimingWithoutBound() {
    assertThat(
            lint(
                rule,
                spec(
                    UNIT
                        + "## REFUND-001 Event\nWhen paid\nThen it Quickly appears\nAnd soon after 3 retries\n")))
        .extracting(LintFinding::line, LintFinding::severity, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                8,
                Severity.WARN,
                "'Quickly' without a bound; state a limit, e.g. 'within 10 seconds'"),
            org.assertj.core.groups.Tuple.tuple(
                9,
                Severity.WARN,
                "'soon' without a bound; state a limit, e.g. 'within 10 seconds'"));
  }
}
