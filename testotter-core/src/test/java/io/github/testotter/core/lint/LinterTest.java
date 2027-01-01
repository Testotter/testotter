package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class LinterTest {

  @Test
  void builtInRulesCoverEveryRuleCodeOnce() {
    assertThat(Rules.builtIn())
        .extracting(LintRule::id)
        .containsExactly(
            "TOL001", "TOL002", "TOL003", "TOL004", "TOL005", "TOL006", "TOL007", "TOL008",
            "TOL009", "TOL010", "TOL011", "TOL012", "TOL013", "TOL014", "TOL015", "TOL016",
            "TOL020");
  }

  @Test
  void runsEveryRuleAndOrdersFindingsByPathLineAndRule() {
    final Linter linter = new Linter(new LintFixture.Stubs().context());

    final List<LintFinding> findings =
        linter.lint(
            new SpecSet(
                List.of(
                    spec("specs/b.md", UNIT + "## Missing ID\n## REFUND-001 R\nGiven x\n"),
                    spec(
                        "specs/a.md",
                        "---\ntestotter: 1\nlevel: unit\nsubject: A\nowner: x\n---\n"))));

    assertThat(findings)
        .extracting(LintFinding::path, LintFinding::line, LintFinding::ruleId)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple("specs/a.md", 4, "TOL005"),
            org.assertj.core.groups.Tuple.tuple("specs/a.md", 5, "TOL010"),
            org.assertj.core.groups.Tuple.tuple("specs/b.md", 6, "TOL001"),
            org.assertj.core.groups.Tuple.tuple("specs/b.md", 7, "TOL003"));
  }

  @Test
  void findingsAndFixesValidateTheirComponents() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new Fix(0, Optional.empty()))
        .withMessageContaining("line");
    assertThat(new Fix(3, Optional.of("## REFUND-004 Title")).replacement())
        .contains("## REFUND-004 Title");
  }

  @Test
  void severitiesFollowTheLld() {
    assertThat(Rules.builtIn())
        .filteredOn(rule -> rule.severity() == Severity.WARN)
        .extracting(LintRule::id)
        .containsExactly("TOL004", "TOL008", "TOL010", "TOL012", "TOL014");
  }
}
