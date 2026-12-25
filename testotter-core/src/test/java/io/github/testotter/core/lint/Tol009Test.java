package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol009Test {

  private final LintRule rule = new Tol009TableHeaderNames();

  @Test
  void identifierHeadersPass() {
    assertThat(
            lint(
                rule,
                spec(UNIT + "## REFUND-001 T\n\n| amount | _result2 |\n|---|---|\n| 1 | x |\n")))
        .isEmpty();
  }

  @Test
  void reportsHeadersThatAreNotIdentifiers() {
    assertThat(
            lint(
                rule,
                spec(
                    UNIT
                        + "## REFUND-001 T\n\n| amount EUR | 2nd | ok |\n|---|---|---|\n| 1 | 2 | 3 |\n")))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                8, "table header '2nd' is not a valid identifier (letters, digits, _)"),
            org.assertj.core.groups.Tuple.tuple(
                8, "table header 'amount EUR' is not a valid identifier (letters, digits, _)"));
  }
}
