package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol003Test {

  private final LintRule rule = new Tol003NoObservableOutcome();

  @Test
  void clausesWithThenOrTablePass() {
    assertThat(
            lint(
                rule,
                spec(
                    UNIT
                        + "## REFUND-001 Then\nWhen x\nThen y\n## REFUND-002 Table\n| a |\n|---|\n| 1 |\n")))
        .isEmpty();
  }

  @Test
  void reportsClausesWithoutOutcome() {
    assertThat(lint(rule, spec(UNIT + "## REFUND-001 No outcome\nGiven x\nWhen y\nAnd z\n")))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                6, "clause REFUND-001 has no Then step and no example table"));
  }
}
