package io.github.testotter.gradle.dsl;

import org.gradle.api.Action;
import org.gradle.api.NamedDomainObjectContainer;
import org.gradle.api.provider.ListProperty;

/** {@code extensions}: enablement and per-extension settings (LLD §26.1). */
public abstract class ExtensionsSpec {

  /** Creates the block; Gradle instantiates it. */
  public ExtensionsSpec() {
    // Managed type: Gradle implements the properties and creates the nested blocks.
  }

  /**
   * {@code extensions.enabled}.
   *
   * @return the IDs
   */
  public abstract ListProperty<String> getEnabled();

  /**
   * {@code extensions.disabled}.
   *
   * @return the IDs
   */
  public abstract ListProperty<String> getDisabled();

  /**
   * The {@code extensions.<id>} blocks configured so far.
   *
   * @return the blocks, by extension ID
   */
  public abstract NamedDomainObjectContainer<ExtensionSettingsSpec> getSettings();

  /**
   * Configures {@code extensions.<id>}.
   *
   * @param id the extension ID
   * @param action the configuration
   */
  public void extension(final String id, final Action<? super ExtensionSettingsSpec> action) {
    getSettings().maybeCreate(id);
    getSettings().named(id, action);
  }
}
