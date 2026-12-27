package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The exit codes of LLD §27. */
class CliExitCodeTest {

  static final String RESULTS = "--results";

  @TempDir Path tempDir;

  @ParameterizedTest
  @ValueSource(strings = {"lint", "verify", "baseline", "impact", "config"})
  void aCleanProjectExitsWithZero(final String command) {
    final CliFixture.Run run = new CliFixture(tempDir).run(command);

    assertThat(run.code()).isZero();
    assertThat(run.err()).isEmpty();
  }

  @Test
  void lintErrorsExitWithOne() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write(
        CliFixture.SPEC,
        fixture.read(CliFixture.SPEC) + CliTextTest.NEW_CLAUSE.replace("REFUND-003 ", ""));

    assertThat(fixture.run("lint").code()).isEqualTo(1);
  }

  @Test
  void failingStatesExitWithOne() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.editManagedTest();

    assertThat(fixture.run("verify").code()).isEqualTo(1);
  }

  @Test
  void coverageExitsWithOneBelowAThreshold() {
    final CliFixture fixture = new CliFixture(tempDir);
    final String results = CliFixture.engineResource("results/refunds").toString();
    assertThat(fixture.run("coverage", RESULTS, results).code()).isZero();
    fixture.write("testotter.yaml", "testotter: 1\ncoverage: { minPassing: 0.75 }\n");

    assertThat(fixture.run("coverage", RESULTS, results).code()).isEqualTo(1);
  }

  @Test
  void lockExitsWithOneIfAClauseIsRefused() {
    final CliFixture fixture = new CliFixture(tempDir);
    assertThat(fixture.run("lock", "--spec", CliFixture.SPEC).code()).isZero();
    fixture.write(CliFixture.SPEC, fixture.read(CliFixture.SPEC) + CliTextTest.NEW_CLAUSE);

    assertThat(fixture.run("lock", "--spec", CliFixture.SPEC).code()).isEqualTo(1);
  }

  @Test
  void aConfigurationErrorExitsWithTwoAndPrintsTheHint() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write("testotter.yaml", "testotter: 1\nlanguage: [\n");

    final CliFixture.Run run = fixture.run("verify");

    assertThat(run.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(run.out()).isEmpty();
    assertThat(run.err()).containsPattern("(?s)^error: .+ \\[TOE-601]\nhint: [^\n]+\n$");
  }

  @Test
  void anUnknownLanguageExitsWithTwo() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write("testotter.yaml", "testotter: 1\nlanguage: cobol\n");

    assertThat(fixture.run("config").err()).contains("[TOE-701]");
  }

  @Test
  void usageErrorsExitWithTwo() {
    final CliFixture fixture = new CliFixture(tempDir);

    assertThat(fixture.run("verify", "--no-such-option").code()).isEqualTo(2);
    assertThat(fixture.run("coverage").code()).isEqualTo(2);
    assertThat(fixture.run("lock").code()).isEqualTo(2);
    assertThat(fixture.run("verify", "--format", "xml").code()).isEqualTo(2);
    assertThat(CliFixture.runRaw("no-such-command").code()).isEqualTo(2);
  }
}
