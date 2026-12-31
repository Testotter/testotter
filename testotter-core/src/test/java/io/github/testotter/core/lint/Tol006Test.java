package io.github.testotter.core.lint;

import static io.github.testotter.core.lint.LintFixture.UNIT;
import static io.github.testotter.core.lint.LintFixture.lint;
import static io.github.testotter.core.lint.LintFixture.spec;
import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Tol006Test {

  private static final String INTEGRATION =
      "---\ntestotter: 1\nlevel: integration\ndriver: payments-api\nprobes: [refund-events, ledger]\n---\n";

  private final LintRule rule = new Tol006IntegrationDriver();

  @Test
  void knownDriverAndProbesPass() {
    final LintFixture.Stubs stubs =
        new LintFixture.Stubs().driver("payments-api").probe("refund-events").probe("ledger");

    assertThat(lint(rule, stubs, spec(INTEGRATION), spec("specs/u.md", UNIT))).isEmpty();
    assertThat(lint(rule, spec("specs/noise.md", LintFixture.NOISE))).isEmpty();
  }

  @Test
  void reportsMissingOrUnknownDriverAndProbes() {
    final LintFixture.Stubs stubs = new LintFixture.Stubs().probe("ledger");

    assertThat(
            lint(
                rule,
                stubs,
                spec(INTEGRATION),
                spec("specs/x.md", "---\ntestotter: 1\nlevel: integration\n---\n")))
        .extracting(LintFinding::path, LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "specs/refund.md", 4, "unknown driver: payments-api"),
            org.assertj.core.groups.Tuple.tuple(
                "specs/refund.md", 5, "unknown probe: refund-events"),
            org.assertj.core.groups.Tuple.tuple(
                "specs/x.md", 3, "missing key 'driver', required for integration specs"));
  }

  @Test
  void reportsAProbeListedMoreThanOnceOnce() {
    final LintFixture.Stubs stubs = new LintFixture.Stubs().driver("payments-api").probe("ledger");

    assertThat(
            lint(
                rule,
                stubs,
                spec(
                    """
                    ---
                    testotter: 1
                    level: integration
                    driver: payments-api
                    probes: [ledger, db, ledger, ledger]
                    ---
                    """)))
        .extracting(LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(5, "probe ledger is listed more than once"),
            org.assertj.core.groups.Tuple.tuple(5, "unknown probe: db"));
  }

  @Test
  void reportsUnknownFixturesAndFixturesListedMoreThanOnce() {
    final LintFixture.Stubs stubs =
        new LintFixture.Stubs().driver("payments-api").fixtures("orders").fixtures("accounts");

    assertThat(
            lint(
                rule,
                stubs,
                spec(
                    """
                    ---
                    testotter: 1
                    level: integration
                    driver: payments-api
                    fixtures: [orders, cards, accounts, orders]
                    ---
                    """),
                spec(
                    "specs/known.md",
                    """
                    ---
                    testotter: 1
                    level: integration
                    driver: payments-api
                    fixtures: [orders, accounts]
                    ---
                    """)))
        .extracting(LintFinding::path, LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "specs/refund.md", 5, "fixtures orders is listed more than once"),
            org.assertj.core.groups.Tuple.tuple("specs/refund.md", 5, "unknown fixtures: cards"));
  }
}
