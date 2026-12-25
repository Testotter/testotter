package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol011Test {

  private static final String SPEC =
      "---\ntestotter: 1\nlevel: unit\nsubject: A\nsteering: [assertj, fixed-clock]\n---\n";

  private final LintRule rule = new Tol011UnknownSteering();

  @Test
  void definedRuleSetsPass() {
    assertThat(
            lint(
                rule,
                new LintFixture.Stubs().steering("assertj").steering("fixed-clock"),
                spec(SPEC)))
        .isEmpty();
  }

  @Test
  void reportsUndefinedRuleSets() {
    assertThat(lint(rule, new LintFixture.Stubs().steering("assertj"), spec(SPEC)))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(5, "unknown steering rule set: fixed-clock"));
  }
}
