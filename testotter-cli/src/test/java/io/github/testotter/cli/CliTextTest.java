package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.engine.TestotterVersion;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The text output of every command. */
class CliTextTest {

  /** A clause no managed test claims. */
  static final String NEW_CLAUSE =
      """

      ## REFUND-003 Partial refund
      - When a partial refund is requested
      - Then the partial amount is refunded
      """;

  @TempDir Path tempDir;

  @Test
  void verifyPrintsTheConsoleReport() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.editManagedTest();
    fixture.write("specs/broken.md", "---\ntestotter: [\n---\n# Broken\n");

    final CliFixture.Run run = fixture.run("verify");

    assertThat(run.out())
        .startsWith("Testotter: 1 problem, 1 warning\n  TEST_EDITED")
        .contains("then testotter generate\n")
        .endsWith("  invalid specification specs/broken.md; testotter lint shows the errors\n");
    assertThat(run.err()).isEmpty();
  }

  @Test
  void lintPrintsFindingsFixesAndASummary() {
    final CliFixture fixture = new CliFixture(tempDir);
    assertThat(fixture.run("lint").out()).isEqualTo("Testotter lint: no findings\n");
    fixture.write(
        CliFixture.SPEC, fixture.read(CliFixture.SPEC) + NEW_CLAUSE.replace("REFUND-003 ", ""));

    final CliFixture.Run before = fixture.run("lint");
    final CliFixture.Run fixed = fixture.run("lint", "--fix");

    assertThat(before.out())
        .containsPattern("(?m)^specs/refund\\.md:\\d+: error TOL001 .+$")
        .containsPattern("(?m)^Testotter lint: [1-9]\\d* error\\(s\\), \\d+ warning\\(s\\)$");
    assertThat(fixed.out()).contains("fixed specs/refund.md\n");
  }

  @Test
  void coveragePrintsLevelsRatiosAndBreaches() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write("testotter.yaml", "testotter: 1\ncoverage: { minPassing: 0.75 }\n");

    final CliFixture.Run run =
        fixture.run(
            "coverage", "--results", CliFixture.engineResource("results/refunds").toString());

    assertThat(run.out())
        .isEqualTo(
            """
            Testotter coverage: 2 clause(s), L0 0, L1 1, L2 1, L3 0
              passing 0.50, strong 0.00
              below threshold coverage.minPassing: 0.50 < 0.75
            """);
  }

  @Test
  void baselineLockAndImpactPrintOneLinePerItem() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write(CliFixture.SPEC, fixture.read(CliFixture.SPEC) + NEW_CLAUSE);

    final CliFixture.Run baseline = fixture.run("baseline");
    final CliFixture.Run lock = fixture.run("lock", "--spec", CliFixture.SPEC);
    final CliFixture.Run one =
        fixture.run("lock", "--spec", CliFixture.SPEC, "--clause", "REFUND-001");
    fixture.replace("testotter/steering/assertj.md", "for all assertions", "for every assertion");
    final CliFixture.Run impact = fixture.run("impact");

    assertThat(baseline.out())
        .startsWith("Testotter baseline: testotter/baseline.json has ")
        .endsWith(" removed\n");
    assertThat(lock.out())
        .isEqualTo(
            """
            refused REFUND-003: no managed test claims the clause
            Testotter lock: specs/refund.md, 0 locked, 1 refused
            """);
    assertThat(one.out())
        .isEqualTo("locked REFUND-001\nTestotter lock: specs/refund.md, 1 locked, 0 refused\n");
    assertThat(impact.out())
        .startsWith("specs/refund.md REFUND-001: steering\nspecs/refund.md REFUND-002: steering")
        .endsWith("\nTestotter impact: 2 clause(s)\n");
  }

  @Test
  void configPrintsTheSourceOfEachValue() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write("testotter.yaml", "testotter: 1\ncoverage: { minPassing: 0.5 }\n");

    final CliFixture.Run run = fixture.run("config");

    assertThat(run.out())
        .contains("coverage.minPassing = 0.5  # testotter.yaml:2\n")
        .contains("language = java  # default\n");
    assertThat(run.code()).isZero();
  }

  @Test
  void versionAndHelp() {
    assertThat(CliFixture.runRaw("--version").out())
        .isEqualTo("testotter " + TestotterVersion.current() + "\n");
    assertThat(CliFixture.runRaw("--help").out())
        .contains("lint", "verify", "coverage", "baseline", "lock", "impact", "config");
    assertThat(CliFixture.runRaw("verify", "--help").out())
        .contains("--project-dir", "--config", "--extensions-dir", "--classpath", "--format");
  }
}
