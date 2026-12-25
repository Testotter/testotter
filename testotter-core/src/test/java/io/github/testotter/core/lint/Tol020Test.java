package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol020Test {

  private final LintRule rule = new Tol020InvalidPending();

  @Test
  void validPendingPasses() {
    assertThat(
            lint(
                rule,
                spec(
                    """
                    ---
                    testotter: 1
                    level: unit
                    subject: A
                    pending: {ticket: PAY-1, until: 2027-01-31}
                    ---
                    ## REFUND-001 R
                    Then a
                    <!-- testotter:pending ticket=PAY-2 until=2027-02-01 -->
                    """),
                spec("specs/b.md", UNIT)))
        .isEmpty();
  }

  @Test
  void ignoresErrorsOfOtherRules() {
    assertThat(lint(rule, spec("specs/noise.md", LintFixture.NOISE))).isEmpty();
  }

  @Test
  void reportsEmptyTicketsAndInvalidDates() {
    assertThat(
            lint(
                rule,
                spec(
                    "specs/a.md",
                    """
                    ---
                    testotter: 1
                    level: unit
                    subject: A
                    pending: {ticket: "", until: 2027-01-31}
                    ---
                    ## REFUND-001 R
                    Then a
                    <!-- testotter:pending ticket= until=2027-02-01 -->
                    ## REFUND-002 S
                    Then b
                    <!-- testotter:pending ticket=PAY-1 until=soon -->
                    """),
                spec(
                    "specs/b.md",
                    "---\ntestotter: 1\nlevel: unit\nsubject: A\npending: {ticket: PAY-1, until: x}\n---\n")))
        .extracting(LintFinding::path, LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "specs/a.md", 5, "pending needs a non-empty ticket"),
            org.assertj.core.groups.Tuple.tuple(
                "specs/a.md", 9, "pending needs a non-empty ticket"),
            org.assertj.core.groups.Tuple.tuple(
                "specs/a.md", 12, "pending until must be an ISO date (YYYY-MM-DD), not 'soon'"),
            org.assertj.core.groups.Tuple.tuple(
                "specs/b.md", 5, "'pending.until' must be an ISO date (YYYY-MM-DD), not 'x'"));
  }

  @Test
  void reportsAPendingValueOfTheWrongTypeAndFindsTheMarkerLine() {
    assertThat(
            lint(
                rule,
                spec(
                    """
                    ---
                    testotter: 1
                    level: unit
                    subject: A
                    pending: PAY-1
                    ---
                    ## REFUND-001 R
                    <!-- testotter:renamed-from REFUND-000 --> <!-- testotter:skip -->
                    Then a
                    <!-- testotter:pending ticket= until=2027-02-01 -->
                    """)))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(5, "'pending' must be a map {ticket, until}"),
            org.assertj.core.groups.Tuple.tuple(10, "pending needs a non-empty ticket"));
  }
}
