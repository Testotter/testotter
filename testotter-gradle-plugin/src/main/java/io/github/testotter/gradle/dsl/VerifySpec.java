package io.github.testotter.gradle.dsl;

import org.gradle.api.Action;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Nested;

/** {@code verify} (LLD §26.1). */
public abstract class VerifySpec {

  /** Creates the block; Gradle instantiates it. */
  public VerifySpec() {
    // Managed type: Gradle implements the properties and creates the nested blocks.
  }

  /**
   * {@code verify.inputsChanged}: {@code "warn"} or {@code "fail"}.
   *
   * @return the policy
   */
  public abstract Property<String> getInputsChanged();

  /**
   * {@code verify.orphans}.
   *
   * @return the block
   */
  @Nested
  public abstract OrphansSpec getOrphans();

  /**
   * Configures {@code verify.orphans}.
   *
   * @param action the configuration
   */
  public void orphans(final Action<? super OrphansSpec> action) {
    action.execute(getOrphans());
  }

  /**
   * {@code verify.pending}.
   *
   * @return the block
   */
  @Nested
  public abstract PendingSpec getPending();

  /**
   * Configures {@code verify.pending}.
   *
   * @param action the configuration
   */
  public void pending(final Action<? super PendingSpec> action) {
    action.execute(getPending());
  }
}
