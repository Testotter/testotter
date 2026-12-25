package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol013Test {

  private final LintRule rule = new Tol013InvalidSyntax();

  @Test
  void validSyntaxAndErrorsOfOtherRulesPass() {
    assertThat(
            lint(
                rule,
                spec(UNIT + "## REFUND-001 R\nThen a\n<!-- testotter:renamed-from bad -->\n"),
                spec("specs/b.md", "---\ntestotter: 1\nlevel: unit\npending: {ticket: x}\n---\n")))
        .isEmpty();
  }

  @Test
  void reportsInvalidFrontMatterAndUnknownMarkers() {
    assertThat(
            lint(
                rule,
                spec("specs/a.md", "---\ntestotter: 2\nlevel: unit\nsubject: A\ntags: x\n---\n"),
                spec("specs/b.md", UNIT + "## REFUND-001 R\nThen a\n<!-- testotter:skip -->\n")))
        .extracting(LintFinding::path, LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "specs/a.md", 2, "unsupported format version 2; supported: 1"),
            org.assertj.core.groups.Tuple.tuple(
                "specs/a.md", 5, "'tags' must be a list of strings"),
            org.assertj.core.groups.Tuple.tuple(
                "specs/b.md", 8, "unknown marker 'testotter:skip'"));
  }
}
