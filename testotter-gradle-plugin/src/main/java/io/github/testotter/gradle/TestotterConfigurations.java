package io.github.testotter.gradle;

import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;

/**
 * The plugin's own resolvable configurations (LLD §16.2). They are empty until a task needs them:
 * steering packs and extensions are resolved by the deterministic tasks, the generator class path
 * only by AI tasks.
 */
final class TestotterConfigurations {

  static final String STEERING = "testotterSteering";
  static final String GENERATOR = "testotterGenerator";
  static final String EXTENSIONS = "testotterExtensions";

  private TestotterConfigurations() {}

  static void create(final Project project) {
    resolvable(project, STEERING, "Steering pack JARs (LLD §23.5).");
    resolvable(
        project,
        GENERATOR,
        "testotter-generate, the agent adapters and testotter-credentials-aws; resolved only by"
            + " AI tasks.");
    resolvable(
        project,
        EXTENSIONS,
        "Organization extension JARs: policy, audit, credentials, context policies, guardrails,"
            + " steering sources, report sinks.");
  }

  private static void resolvable(final Project project, final String name, final String text) {
    final Configuration configuration = project.getConfigurations().create(name);
    configuration.setDescription(text);
    configuration.setCanBeConsumed(false);
    configuration.setCanBeResolved(true);
  }
}
