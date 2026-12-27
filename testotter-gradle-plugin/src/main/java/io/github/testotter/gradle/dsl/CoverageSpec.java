package io.github.testotter.gradle.dsl;

import org.gradle.api.provider.Property;

/** {@code coverage} (LLD §26.1). */
public abstract class CoverageSpec {

  /** Creates the block; Gradle instantiates it. */
  public CoverageSpec() {
    // Managed type: Gradle implements the properties.
  }

  /**
   * {@code coverage.minPassing}, from 0 to 1.
   *
   * @return the threshold
   */
  public abstract Property<Double> getMinPassing();

  /**
   * {@code coverage.minStrong}, from 0 to 1.
   *
   * @return the threshold
   */
  public abstract Property<Double> getMinStrong();

  /**
   * {@code coverage.cobertura}.
   *
   * @return whether Cobertura XML is written
   */
  public abstract Property<Boolean> getCobertura();

  /**
   * {@code coverage.html}.
   *
   * @return whether the HTML report is written
   */
  public abstract Property<Boolean> getHtml();
}
