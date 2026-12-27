package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Path options (LLD §27.1): relative to the working directory, OS separators accepted, project
 * paths printed with {@code /}. On Windows CI these tests run with {@code \} paths and drive
 * letters.
 */
class CliPathTest {

  private static final String PROJECT_DIR = "--project-dir";
  private static final String PROJECT = "refunds";
  private static final String SPEC = "--spec";

  @TempDir Path tempDir;

  @Test
  void relativePathsAreRelativeToTheWorkingDirectory() throws IOException {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write("config/custom.yaml", "testotter: 1\ncoverage: { minPassing: 0.75 }\n");
    TestFiles.copy(CliFixture.engineResource("results/refunds"), tempDir.resolve("results"));
    Files.createDirectories(tempDir.resolve("ext"));
    final String spec = PROJECT + File.separator + "specs" + File.separator + "refund.md";

    final CliFixture.Run lock =
        CliFixture.runFrom(tempDir, "lock", PROJECT_DIR, PROJECT, SPEC, spec);
    final CliFixture.Run coverage =
        CliFixture.runFrom(
            tempDir,
            "coverage",
            PROJECT_DIR,
            PROJECT,
            "--config",
            PROJECT + "/config/custom.yaml",
            "--results",
            "results",
            "--extensions-dir",
            "ext",
            "--classpath",
            "missing/classes" + File.pathSeparator + PROJECT + "/src/main/java");

    assertThat(lock.out()).endsWith("Testotter lock: specs/refund.md, 2 locked, 0 refused\n");
    assertThat(lock.code()).isZero();
    assertThat(coverage.out()).contains("below threshold coverage.minPassing: 0.50 < 0.75\n");
    assertThat(coverage.code()).isEqualTo(1);
    assertThat(coverage.err()).isEmpty();
  }

  @Test
  void theProjectDirDefaultsToTheWorkingDirectory() {
    final CliFixture fixture = new CliFixture(tempDir);

    final CliFixture.Run run = CliFixture.runFrom(fixture.dir, "config");

    assertThat(run.code()).isZero();
    assertThat(run.out()).contains("language = java  # default\n");
  }

  @Test
  void aProjectDirThatIsNotADirectoryIsAUsageError() {
    final CliFixture.Run run = CliFixture.runFrom(tempDir, "verify", PROJECT_DIR, "missing");

    assertThat(run.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(run.err())
        .startsWith("--project-dir " + CliPaths.slashes(tempDir.resolve("missing")))
        .contains(" is not a directory\n")
        .doesNotContain("\u001b");
  }

  @Test
  void specAndConfigMustBeInsideTheProject() {
    final CliFixture fixture = new CliFixture(tempDir);

    final CliFixture.Run spec = fixture.run("lock", SPEC, "../outside.md");
    final CliFixture.Run project = fixture.run("lock", SPEC, ".");
    final CliFixture.Run config = fixture.run("config", "--config", "../testotter.yaml");

    assertThat(spec.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(spec.err()).startsWith("--spec ").contains(" is not inside the project ");
    assertThat(project.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(config.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(config.err()).startsWith("--config ");
  }

  @Test
  void resultsMustBeADirectory() {
    final CliFixture.Run run = new CliFixture(tempDir).run("coverage", "--results", "missing");

    assertThat(run.code()).isEqualTo(TestotterCli.CONFIGURATION_ERROR);
    assertThat(run.err()).startsWith("--results ").contains(" is not a directory\n");
  }
}
