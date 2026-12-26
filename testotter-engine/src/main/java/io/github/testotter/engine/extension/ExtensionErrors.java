package io.github.testotter.engine.extension;

import io.github.testotter.model.TestotterException;

/** The extension errors (LLD §17, §24). */
final class ExtensionErrors {

  private ExtensionErrors() {}

  /** Error TOE-611: the enablement in {@code testotter.yaml} cannot be applied. */
  static TestotterException enablement(final String message) {
    return new TestotterException(
        "TOE-611", message, "fix extensions.enabled and extensions.disabled in testotter.yaml");
  }

  /** Error TOE-612: two extensions of one SPI share an ID. */
  static TestotterException duplicate(final String message) {
    return new TestotterException(
        "TOE-612", message, "remove one of the extensions from the extension class path");
  }

  /** Error TOE-613: an extension does not support this SPI version. */
  static TestotterException incompatible(final String message, final Throwable cause) {
    return new TestotterException(
        "TOE-613", message, "use an extension version built for this Testotter version", cause);
  }

  /** Error TOE-614: an extension cannot be loaded or initialised. */
  static TestotterException failed(final String message, final Throwable cause) {
    return new TestotterException(
        "TOE-614", message, "check the extension and its settings in testotter.yaml", cause);
  }
}
