package io.github.testotter.engine.extension;

import java.util.Objects;

/**
 * A class loader to discover extensions in (LLD §24.1). Extensions found through a built-in source
 * are enabled by default; others run only when listed in {@code extensions.enabled}.
 *
 * @param loader the class loader
 * @param builtIn whether it holds the distribution's own extensions (Gradle: the plugin class path
 *     and {@code testotterGenerator}; CLI: {@code lib/}) rather than user extensions (Gradle:
 *     {@code testotterExtensions}; CLI: {@code --extensions-dir})
 */
public record ExtensionSource(ClassLoader loader, boolean builtIn) {

  /** Rejects a missing loader. */
  public ExtensionSource {
    Objects.requireNonNull(loader, "loader");
  }

  /**
   * A source of built-in extensions.
   *
   * @param loader the class loader
   * @return the source
   */
  public static ExtensionSource builtIn(final ClassLoader loader) {
    return new ExtensionSource(loader, true);
  }

  /**
   * A source of user extensions.
   *
   * @param loader the class loader
   * @return the source
   */
  public static ExtensionSource external(final ClassLoader loader) {
    return new ExtensionSource(loader, false);
  }
}
