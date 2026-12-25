package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol005Test {

  private final LintRule rule = new Tol005UnitSubject();

  @Test
  void existingSubjectPasses() {
    assertThat(lint(rule, spec(UNIT + "## REFUND-001 R\nThen ok\n"))).isEmpty();
    assertThat(lint(rule, spec("specs/noise.md", LintFixture.NOISE))).isEmpty();
    assertThat(lint(rule, spec("---\ntestotter: 1\nlevel: integration\ndriver: api\n---\n")))
        .isEmpty();
  }

  @Test
  void reportsMissingOrUnknownSubject() {
    assertThat(lint(rule, spec("---\ntestotter: 1\nlevel: unit\n---\n")))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                3, "missing key 'subject', required for unit specs"));
    assertThat(lint(rule, spec("---\ntestotter: 1\nlevel: unit\nsubject: com.acme.Missing\n---\n")))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(4, "subject class not found: com.acme.Missing"));
  }
}
