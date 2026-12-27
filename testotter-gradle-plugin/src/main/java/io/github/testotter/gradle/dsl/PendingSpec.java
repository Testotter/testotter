package io.github.testotter.gradle.dsl;

import org.gradle.api.provider.Property;

/** {@code verify.pending} (LLD §26.1). */
public abstract class PendingSpec {

  /** Creates the block; Gradle instantiates it. */
  public PendingSpec() {
    // Managed type: Gradle implements the properties.
  }

  /**
   * {@code verify.pending.enabled}.
   *
   * @return whether pending clauses are allowed
   */
  public abstract Property<Boolean> getEnabled();
}
