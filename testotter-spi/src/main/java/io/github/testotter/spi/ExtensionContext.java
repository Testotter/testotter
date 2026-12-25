package io.github.testotter.spi;

import java.util.Map;
import java.util.Objects;

/**
 * Context passed to {@link TestotterExtension#init}: the extension's settings from {@code
 * extensions.<id>.settings} in {@code testotter.yaml} (LLD §24).
 *
 * @param extensionId the ID of the extension being initialised
 * @param settings the settings, possibly empty
 */
public record ExtensionContext(String extensionId, Map<String, String> settings) {

  /** Rejects missing components and copies the settings. */
  public ExtensionContext {
    Objects.requireNonNull(extensionId, "extensionId");
    settings = Map.copyOf(settings);
  }
}
