package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol002Test {

  private final LintRule rule = new Tol002DuplicateClauseId();

  @Test
  void uniqueIdsPass() {
    assertThat(
            lint(
                rule,
                spec("specs/a.md", UNIT + "## REFUND-001 One\nThen a\n"),
                spec("specs/b.md", UNIT + "## REFUND-002 Two\nThen b\n")))
        .isEmpty();
  }

  @Test
  void reportsDuplicatesAcrossTheModuleAfterTheFirst() {
    assertThat(
            lint(
                rule,
                spec("specs/b.md", UNIT + "## REFUND-001 Again\nThen b\n"),
                spec(
                    "specs/a.md",
                    UNIT + "## REFUND-001 One\nThen a\n## REFUND-001 Twice\nThen c\n")))
        .extracting(LintFinding::path, LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "specs/a.md", 8, "duplicate clause ID REFUND-001, first defined at specs/a.md:6"),
            org.assertj.core.groups.Tuple.tuple(
                "specs/b.md", 6, "duplicate clause ID REFUND-001, first defined at specs/a.md:6"));
    assertThat(rule.id()).isEqualTo("TOL002");
    assertThat(rule.severity()).isEqualTo(Severity.ERROR);
  }
}
