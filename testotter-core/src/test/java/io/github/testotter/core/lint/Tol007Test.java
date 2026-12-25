package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol007Test {

  private final LintRule rule = new Tol007UnknownRenameSource();

  @Test
  void renameFromALockKeyOrPreviousIdPasses() {
    final LintFixture.Stubs stubs =
        new LintFixture.Stubs().lockEntry("REFUND-001").lockEntry("REFUND-009", "REFUND-004");

    assertThat(
            lint(
                rule,
                stubs,
                spec(
                    UNIT
                        + "## REFUND-011 New\n<!-- testotter:renamed-from REFUND-001 -->\nThen a\n"
                        + "## REFUND-012 Newer\nThen b\n<!-- testotter:renamed-from REFUND-004 -->\n")))
        .isEmpty();
  }

  @Test
  void ignoresErrorsOfOtherRules() {
    assertThat(lint(rule, spec("specs/noise.md", LintFixture.NOISE))).isEmpty();
  }

  @Test
  void reportsUnknownOrMalformedRenameSources() {
    assertThat(
            lint(
                rule,
                spec(
                    UNIT
                        + "## REFUND-011 New\nThen a\n<!-- testotter:renamed-from REFUND-001 -->\n"
                        + "## REFUND-012 Bad\n<!-- testotter:renamed-from refund-1 -->\n")))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                8, "renamed-from REFUND-001 is not in the lock file of this spec"),
            org.assertj.core.groups.Tuple.tuple(
                10, "renamed-from needs one clause ID, not 'refund-1'"));
  }
}
