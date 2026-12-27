package io.github.testotter.gradle.dsl;

import org.gradle.api.Named;
import org.gradle.api.provider.MapProperty;

/** {@code extensions.<id>}: the settings of one extension (LLD §26.1). */
public abstract class ExtensionSettingsSpec implements Named {

  /** Creates the block; Gradle instantiates it with its name. */
  public ExtensionSettingsSpec() {
    // Managed type: Gradle implements the name and the properties.
  }

  /**
   * {@code extensions.<id>.settings}.
   *
   * @return the settings
   */
  public abstract MapProperty<String, String> getSettings();
}
