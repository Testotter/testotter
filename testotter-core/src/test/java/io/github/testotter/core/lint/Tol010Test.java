package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol010Test {

  private final LintRule rule = new Tol010UnknownFrontMatterKey();

  @Test
  void knownKeysPass() {
    assertThat(lint(rule, spec(UNIT), spec("specs/x.md", "---\ntestotter: 1\nowner: x\n---\n")))
        .isEmpty();
  }

  @Test
  void reportsUnknownKeys() {
    assertThat(
            lint(rule, spec("---\ntestotter: 1\nlevel: unit\nsubject: A\nowner: payments\n---\n")))
        .extracting(LintFinding::line, LintFinding::severity, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                5, Severity.WARN, "unknown front matter key 'owner'"));
  }
}
