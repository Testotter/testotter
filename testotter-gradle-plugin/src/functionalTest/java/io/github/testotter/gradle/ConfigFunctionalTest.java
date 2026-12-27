package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.testkit.runner.BuildResult;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code testotterConfig} on {@code projects/config} (plan T7.2): the Kotlin DSL of LLD §16.3
 * overrides {@code testotter.yaml} per property and every line names its source.
 */
class ConfigFunctionalTest {

  @TempDir Path dir;

  @Test
  void printsTheMergedConfigurationWithSources() {
    final Path project = FunctionalProjects.copy("config", dir);

    final BuildResult first = FunctionalProjects.runner(project, "testotterConfig", "-q").build();
    final BuildResult second = FunctionalProjects.runner(project, "testotterConfig").build();

    assertThat(first.getOutput())
        .contains("coverage.minPassing = 0.8  # gradle\n")
        .contains("coverage.html = false  # testotter.yaml:3\n")
        .contains("language = java  # testotter.yaml:2\n")
        .contains("coverage.minStrong = 0.0  # default\n")
        .contains("specs = [docs/specs]  # gradle\n")
        .contains("steering.dirs = [testotter/steering]  # gradle\n")
        .contains("agent.generate.settings = {model: m1}  # gradle\n")
        .contains("agent.budget.maxCostUsd = 2.5  # gradle\n")
        .contains("verify.orphans.baseline = testotter/baseline.json  # gradle\n")
        .contains("verify.inputsChanged = fail  # gradle\n")
        .contains("extensions.my-org-policy.settings = {required: true}  # gradle\n");
    assertThat(second.getOutput()).contains("Configuration cache entry reused.");
  }

  @Test
  void anInvalidFileFailsWithCodeAndHint() throws IOException {
    final Path project = FunctionalProjects.copy("config", dir);
    Files.writeString(
        project.resolve("testotter.yaml"), "testotter: 1\nunknown: 1\n", StandardCharsets.UTF_8);

    final BuildResult result = FunctionalProjects.runner(project, "testotterConfig").buildAndFail();

    assertThat(result.getOutput())
        .contains("testotter.yaml:2: unknown key unknown")
        .contains("[TOE-601]")
        .contains("hint: fix the listed keys");
  }
}
