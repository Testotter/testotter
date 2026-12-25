package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol001Test {

  private final LintRule rule = new Tol001HeadingWithoutId();

  @Test
  void headingsWithIdsPass() {
    assertThat(
            lint(rule, spec(UNIT + "## REFUND-001 Refund\nThen ok\n```\n## Not a heading\n```\n")))
        .isEmpty();
  }

  @Test
  void reportsHeadingsWithoutId() {
    assertThat(lint(rule, spec(UNIT + "## Refund without ID\nThen ok\n")))
        .singleElement()
        .satisfies(finding -> {
          assertThat(finding.ruleId()).isEqualTo("TOL001");
          assertThat(finding.severity()).isEqualTo(Severity.ERROR);
          assertThat(finding.path()).isEqualTo("specs/refund.md");
          assertThat(finding.line()).isEqualTo(6);
          assertThat(finding.message()).contains("'Refund without ID'");
        });
  }
}
