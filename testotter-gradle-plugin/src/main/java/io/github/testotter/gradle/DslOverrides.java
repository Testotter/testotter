package io.github.testotter.gradle;

import io.github.testotter.gradle.dsl.AgentRoleSpec;
import io.github.testotter.gradle.dsl.AgentSpec;
import io.github.testotter.gradle.dsl.CoverageSpec;
import io.github.testotter.gradle.dsl.ExtensionsSpec;
import io.github.testotter.gradle.dsl.GenerateSpec;
import io.github.testotter.gradle.dsl.TestotterExtension;
import io.github.testotter.gradle.dsl.VerifySpec;
import java.nio.file.Path;
import java.util.Map;
import org.gradle.api.InvalidUserDataException;

/**
 * The {@code testotter { }} values as configuration overrides of the front end {@code gradle} (LLD
 * §16.3, §26.2): a scalar when it is set, a list, map or file collection when it is not empty.
 * Files become project-relative paths with {@code /} and must lie inside the project.
 */
final class DslOverrides {

  /** The front-end name in configuration sources. */
  static final String FRONT_END = "gradle";

  private final OverrideValues values;

  private DslOverrides(final Path projectDir) {
    this.values = new OverrideValues(projectDir);
  }

  /**
   * The overrides of an extension.
   *
   * @param extension the DSL
   * @param projectDir the project directory
   * @return the overrides, in key order
   * @throws InvalidUserDataException for a file outside the project
   */
  static Map<String, Object> of(final TestotterExtension extension, final Path projectDir) {
    final DslOverrides overrides = new DslOverrides(projectDir);
    overrides.values.files("specs", extension.getSpecs());
    overrides.values.scalar("language", extension.getLanguage());
    overrides.values.list("steering.packs", extension.getSteering().getPacks());
    overrides.values.files("steering.dirs", extension.getSteering().getDirs());
    overrides.agent(extension.getAgent());
    overrides.generate(extension.getGenerate());
    overrides.verify(extension.getVerify());
    overrides.coverage(extension.getCoverage());
    overrides.extensions(extension.getExtensionsBlock());
    return overrides.values.asMap();
  }

  private void agent(final AgentSpec agent) {
    role("agent.generate", agent.getGenerate());
    role("agent.review", agent.getReview());
    values.scalar("agent.budget.maxCostUsd", agent.getBudget().getMaxCostUsd());
    values.scalar("agent.budget.maxTokens", agent.getBudget().getMaxTokens());
    values.scalar("agent.budget.maxClauses", agent.getBudget().getMaxClauses());
    values.scalar("agent.maxAttempts", agent.getMaxAttempts());
  }

  private void role(final String key, final AgentRoleSpec role) {
    values.scalar(key + ".adapter", role.getAdapter());
    values.map(key + ".settings", role.getSettings());
  }

  private void generate(final GenerateSpec generate) {
    values.list("generate.contextAllowlist", generate.getContextAllowlist());
    values.list("generate.redact", generate.getRedact());
    values.scalar("generate.runIntegration", generate.getRunIntegration());
    values.scalar("generate.maxTimeoutSeconds", generate.getMaxTimeoutSeconds());
    values.scalar("generate.integrationPackage", generate.getIntegrationPackage());
  }

  private void verify(final VerifySpec verify) {
    values.scalar("verify.inputsChanged", verify.getInputsChanged());
    values.file("verify.orphans.baseline", verify.getOrphans().getBaseline());
    values.scalar("verify.orphans.failOnNew", verify.getOrphans().getFailOnNew());
    values.list("verify.orphans.exclude", verify.getOrphans().getExclude());
    values.scalar("verify.pending.enabled", verify.getPending().getEnabled());
  }

  private void coverage(final CoverageSpec coverage) {
    values.scalar("coverage.minPassing", coverage.getMinPassing());
    values.scalar("coverage.minStrong", coverage.getMinStrong());
    values.scalar("coverage.cobertura", coverage.getCobertura());
    values.scalar("coverage.html", coverage.getHtml());
  }

  private void extensions(final ExtensionsSpec extensions) {
    values.list("extensions.enabled", extensions.getEnabled());
    values.list("extensions.disabled", extensions.getDisabled());
    extensions
        .getSettings()
        .forEach(
            spec -> values.map("extensions." + spec.getName() + ".settings", spec.getSettings()));
  }
}
