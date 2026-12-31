package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import org.junit.jupiter.api.Test;

class Tol014Test {

  private final LintRule rule = new Tol014IneffectiveKey();

  @Test
  void keysOfTheSpecsLevelPass() {
    final String integration =
        """
        ---
        testotter: 1
        level: integration
        driver: payments-api
        probes: [ledger]
        fixtures: [orders]
        ---
        """;
    final String unit =
        "---\ntestotter: 1\nlevel: unit\nsubject: com.acme.Refunds\ncontextBodies: true\n---\n";

    assertThat(
            lint(
                rule,
                spec("specs/i.md", integration),
                spec("specs/u.md", unit),
                spec("specs/plain.md", UNIT),
                spec("specs/noise.md", LintFixture.NOISE)))
        .isEmpty();
  }

  @Test
  void reportsDriverAndProbesOnAUnitSpec() {
    final String unit =
        """
        ---
        testotter: 1
        level: unit
        subject: com.acme.Refunds
        probes: [ledger]
        driver: payments-api
        fixtures: [orders]
        ---
        """;

    assertThat(lint(rule, spec(unit)))
        .extracting(LintFinding::line, LintFinding::severity, LintFinding::message)
        .containsExactly(
            tuple(5, Severity.WARN, "'probes' has no effect on unit specs"),
            tuple(6, Severity.WARN, "'driver' has no effect on unit specs"),
            tuple(7, Severity.WARN, "'fixtures' has no effect on unit specs"));
  }

  @Test
  void reportsSubjectAndContextBodiesOnAnIntegrationSpec() {
    final String integration =
        """
        ---
        testotter: 1
        level: integration
        driver: payments-api
        subject: com.acme.Refunds
        contextBodies: false
        ---
        """;

    assertThat(lint(rule, spec(integration)))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            tuple(5, "'subject' has no effect on integration specs"),
            tuple(6, "'contextBodies' has no effect on integration specs"));
  }
}
