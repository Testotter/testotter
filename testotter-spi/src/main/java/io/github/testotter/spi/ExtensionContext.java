package io.github.testotter.spi;

import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Context passed to {@link TestotterExtension#init}: the extension's settings from {@code
 * extensions.<id>.settings} in {@code testotter.yaml} and the project directory (LLD §24).
 *
 * @param extensionId the ID of the extension being initialised
 * @param settings the settings, possibly empty
 * @param projectDir the directory of the project the engine works on, against which an extension
 *     resolves relative paths of its settings; empty outside a project, for example in a TCK
 *     contract
 */
public record ExtensionContext(
    String extensionId, Map<String, String> settings, Optional<Path> projectDir) {

  /** Rejects missing components and copies the settings. */
  public ExtensionContext {
    Objects.requireNonNull(extensionId, "extensionId");
    settings = Map.copyOf(settings);
    Objects.requireNonNull(projectDir, "projectDir");
  }

  /**
   * Creates a context without a project directory.
   *
   * @param extensionId the ID of the extension being initialised
   * @param settings the settings, possibly empty
   */
  public ExtensionContext(final String extensionId, final Map<String, String> settings) {
    this(extensionId, settings, Optional.empty());
  }
}
