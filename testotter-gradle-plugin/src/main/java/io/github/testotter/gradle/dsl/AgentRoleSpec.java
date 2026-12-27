package io.github.testotter.gradle.dsl;

import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;

/** {@code agent.generate} and {@code agent.review}: an adapter and its settings (LLD §26.1). */
public abstract class AgentRoleSpec {

  /** Creates the block; Gradle instantiates it. */
  public AgentRoleSpec() {
    // Managed type: Gradle implements the properties.
  }

  /**
   * The agent adapter ID.
   *
   * @return the ID
   */
  public abstract Property<String> getAdapter();

  /**
   * The adapter settings.
   *
   * @return the settings
   */
  public abstract MapProperty<String, String> getSettings();
}
