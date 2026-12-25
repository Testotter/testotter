package io.github.testotter.spi;

/**
 * Base interface of every Testotter extension (LLD §23). Extensions are discovered with {@link
 * java.util.ServiceLoader} and run only when enabled (LLD §24).
 */
public interface TestotterExtension {

  /**
   * Returns the unique extension ID.
   *
   * @return a kebab-case ID such as {@code my-org-policy}
   */
  String id();

  /**
   * Returns the range of {@code testotter-spi} versions this extension supports.
   *
   * @return a version range such as {@code [1.0,2.0)}, parseable by {@link SpiVersionRange}
   */
  String spiRange();

  /**
   * Returns the position of this extension among extensions of the same SPI.
   *
   * @return the order; lower runs first
   */
  default int order() {
    return 0;
  }

  /**
   * Initialises the extension with its settings from {@code testotter.yaml}.
   *
   * @param context the extension context; settings may be empty
   */
  default void init(final ExtensionContext context) {
    // Most extensions need no initialisation.
  }
}
