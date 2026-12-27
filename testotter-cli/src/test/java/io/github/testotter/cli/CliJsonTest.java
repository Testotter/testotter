package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code --format json} on the fixtures of T6.4: the JSON is the engine's, byte for byte. */
class CliJsonTest {

  private static final String JSON = "--format=json";

  @TempDir Path tempDir;

  @Test
  void verifyJsonIsTheEngineGolden() {
    final CliFixture fixture = new CliFixture(tempDir);

    final CliFixture.Run run = fixture.run("verify", JSON);

    assertThat(run.out())
        .isEqualTo(
            CliFixture.readFile(CliFixture.engineResource("golden/engine/refunds-verify.json")));
    assertThat(fixture.read("build/testotter/verify/verify.json")).isEqualTo(run.out());
    assertThat(run.code()).isZero();
  }

  @Test
  void coverageJsonIsTheEngineGolden() {
    final CliFixture fixture = new CliFixture(tempDir);

    final CliFixture.Run run =
        fixture.run(
            "coverage", JSON, "--results", CliFixture.engineResource("results/refunds").toString());

    assertThat(run.out())
        .isEqualTo(
            CliFixture.readFile(CliFixture.engineResource("golden/engine/refunds-coverage.json")));
    assertThat(run.code()).isZero();
  }

  @Test
  void lintJsonIsTheLintReport() {
    final CliFixture fixture = new CliFixture(tempDir);

    final CliFixture.Run run = fixture.run("lint", "--format", "JSON");

    assertThat(run.out()).isEqualTo(fixture.read("build/testotter/lint/lint.json"));
    assertThat(run.code()).isZero();
  }

  @Test
  void baselineJson() {
    final CliFixture fixture = new CliFixture(tempDir);

    assertThat(fixture.run("baseline", JSON).out())
        .isEqualTo(CliFixture.resource("golden/cli/baseline.json"));
  }

  @Test
  void lockJsonListsLockedAndRefusedClauses() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write(CliFixture.SPEC, fixture.read(CliFixture.SPEC) + CliTextTest.NEW_CLAUSE);

    final CliFixture.Run run = fixture.run("lock", JSON, "--spec", CliFixture.SPEC);

    assertThat(run.out()).isEqualTo(CliFixture.resource("golden/cli/lock.json"));
    assertThat(run.code()).isEqualTo(1);
  }

  @Test
  void impactJsonListsTheCauses() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.run("lock", "--spec", CliFixture.SPEC);
    fixture.replace("testotter/steering/assertj.md", "for all assertions", "for every assertion");

    assertThat(fixture.run("impact", JSON).out())
        .isEqualTo(CliFixture.resource("golden/cli/impact.json"));
  }

  @Test
  void configJsonCarriesTheSources() {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write("testotter.yaml", "testotter: 1\ncoverage: { minPassing: 0.5 }\n");

    assertThat(fixture.run("config", JSON).out())
        .isEqualTo(CliFixture.resource("golden/cli/config.json"));
  }
}
