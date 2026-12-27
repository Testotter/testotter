package io.github.testotter.gradle.dsl;

import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.provider.ListProperty;

/** {@code steering}: packs and directories (LLD §26.1). */
public abstract class SteeringSpec {

  /** Creates the block; Gradle instantiates it. */
  public SteeringSpec() {
    // Managed type: Gradle implements the properties.
  }

  /**
   * {@code steering.packs}: artifact coordinates of steering packs.
   *
   * @return the coordinates
   */
  public abstract ListProperty<String> getPacks();

  /**
   * {@code steering.dirs}: steering directories inside the project.
   *
   * @return the directories
   */
  public abstract ConfigurableFileCollection getDirs();
}
