package io.github.testotter.gradle.dsl;

import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/** {@code verify.orphans} (LLD §26.1). */
public abstract class OrphansSpec {

  /** Creates the block; Gradle instantiates it. */
  public OrphansSpec() {
    // Managed type: Gradle implements the properties.
  }

  /**
   * {@code verify.orphans.baseline}, inside the project.
   *
   * @return the baseline file
   */
  public abstract RegularFileProperty getBaseline();

  /**
   * {@code verify.orphans.failOnNew}.
   *
   * @return whether new orphans fail
   */
  public abstract Property<Boolean> getFailOnNew();

  /**
   * {@code verify.orphans.exclude}.
   *
   * @return the globs
   */
  public abstract ListProperty<String> getExclude();
}
