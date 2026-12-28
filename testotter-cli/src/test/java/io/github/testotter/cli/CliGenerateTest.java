package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code testotter generate} (plan T9.8, LLD §27). */
class CliGenerateTest {

  private static final String SUMMARY =
      "Testotter generate: 2 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked;"
          + " 150 tokens, $0.01\n";

  @TempDir Path tempDir;

  @Test
  void generateWritesTheAcceptedClassAndVerifyThenPasses() {
    final GenerateProject project = new GenerateProject(tempDir).good();

    final CliFixture.Run run = project.generate();

    assertThat(run.err()).isEmpty();
    assertThat(run.code()).isZero();
    assertThat(run.out())
        .isEqualTo(
            "ACCEPTED specs/refund.md REFUND-001\nACCEPTED specs/refund.md REFUND-002\n" + SUMMARY);
    assertThat(project.fixture.read(GenerateProject.CLASS)).contains("class RefundServiceSpecTest");
    final CliFixture.Run verify = project.fixture.run("verify", "--classpath", project.classpath);
    assertThat(verify.code()).as(verify.out()).isZero();
  }

  @Test
  void theJsonFormatPrintsTheReport() {
    final GenerateProject project = new GenerateProject(tempDir).good();

    final CliFixture.Run run = project.generate("--format", "json");

    assertThat(run.code()).isZero();
    assertThat(run.out())
        .isEqualTo(project.fixture.read("build/testotter/generate/report.json"))
        .startsWith("{\n  \"format\" : 1,");
  }

  @Test
  void onlyAStrictRunFailsOnAnAmbiguousClause() {
    final GenerateProject project =
        new GenerateProject(tempDir)
            .script(
                GenerateProject.BOTH,
                1,
                "{\"status\": \"ambiguous\", \"questions\": [{\"clause\": \"REFUND-002\","
                    + " \"question\": \"Is day 31 inside?\"}]}");

    final CliFixture.Run lenient = project.generate();
    final CliFixture.Run strict = project.generate("--strict");

    assertThat(lenient.code()).isZero();
    assertThat(lenient.out()).startsWith("AMBIGUOUS specs/refund.md REFUND-001");
    assertThat(strict.code()).isEqualTo(1);
  }

  @Test
  void aDryRunWritesOnlyTheReportAndThePrompts() {
    final GenerateProject project = new GenerateProject(tempDir);

    final CliFixture.Run run =
        project.generate(
            "--dry-run",
            "--debug-prompts",
            "--spec",
            project.fixture.dir.resolve(CliFixture.SPEC).toString(),
            "--clause",
            "REFUND-001",
            "--force",
            "--tdd");

    assertThat(run.code()).as(run.err()).isZero();
    assertThat(run.out()).startsWith("SKIPPED specs/refund.md REFUND-001: dry run");
    assertThat(project.fixture.dir.resolve(GenerateProject.CLASS)).doesNotExist();
    assertThat(project.fixture.dir.resolve("build/testotter/generate/report.md")).exists();
    assertThat(project.fixture.dir.resolve("build/testotter/generate/prompts")).isDirectory();
  }

  @Test
  void theRuntimeClassPathRunsTheGeneratedTests() {
    final GenerateProject project = new GenerateProject(tempDir).good();

    final CliFixture.Run run =
        project.generate(
            "--runtime-classpath", project.fixture.dir.resolve("build/main-classes").toString());

    assertThat(run.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(run.err()).contains("[TOE-921]");
    assertThat(Files.exists(project.fixture.dir.resolve(GenerateProject.CLASS))).isFalse();
  }

  @Test
  void anInvalidClauseIdIsAUsageError() {
    final GenerateProject project = new GenerateProject(tempDir);

    final CliFixture.Run run = project.generate("--clause", "refund-1");

    assertThat(run.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(run.err())
        .startsWith("Invalid value for option '--clause' (<id>): invalid clause ID 'refund-1'")
        .contains("Usage: testotter generate");
  }

  @Test
  void twoSpecsWithOneTestClassFailBeforeTheAgent() {
    final GenerateProject project = new GenerateProject(tempDir).good();
    project.fixture.write(
        "specs/copy.md", project.fixture.read(CliFixture.SPEC).replace("REFUND-", "COPY-"));

    final CliFixture.Run run = project.generate();

    assertThat(run.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(run.err()).contains("[TOE-906]");
    assertThat(project.fixture.dir.resolve(GenerateProject.CLASS)).doesNotExist();
  }
}
