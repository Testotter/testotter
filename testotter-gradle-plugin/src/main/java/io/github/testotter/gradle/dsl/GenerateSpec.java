package io.github.testotter.gradle.dsl;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/** {@code generate} (LLD §26.1). */
public abstract class GenerateSpec {

  /** Creates the block; Gradle instantiates it. */
  public GenerateSpec() {
    // Managed type: Gradle implements the properties.
  }

  /**
   * {@code generate.contextAllowlist}: globs of the files an agent may see.
   *
   * @return the globs
   */
  public abstract ListProperty<String> getContextAllowlist();

  /**
   * {@code generate.redact}: patterns removed before an agent call.
   *
   * @return the patterns
   */
  public abstract ListProperty<String> getRedact();

  /**
   * {@code generate.runIntegration}.
   *
   * @return whether generated integration tests are run
   */
  public abstract Property<Boolean> getRunIntegration();

  /**
   * {@code generate.maxTimeoutSeconds}.
   *
   * @return the timeout
   */
  public abstract Property<Integer> getMaxTimeoutSeconds();

  /**
   * {@code generate.integrationPackage}: the package of the managed test classes of integration
   * specs without {@code testClass}.
   *
   * @return the package name
   */
  public abstract Property<String> getIntegrationPackage();
}
