package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.SpiVersionRange;
import io.github.testotter.spi.TestotterExtension;
import java.util.Map;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/**
 * Checks every extension must pass, whatever its SPI (LLD §23, §29).
 *
 * @param <T> the extension SPI
 */
// The checks are public: they are API that extension projects inherit from another package.
@SuppressWarnings("PMD.JUnitJupiterTestShouldBePackagePrivate")
public abstract class ExtensionContract<T extends TestotterExtension> {

  /** Extension IDs are lower-case kebab case, as used in {@code testotter.yaml}. */
  private static final Pattern ID = Pattern.compile("^[a-z][a-z0-9]*+(?:-[a-z0-9]++)*+$");

  /** Creates the contract. */
  protected ExtensionContract() {
    // Subclasses provide the extension.
  }

  /**
   * Returns the extension under test.
   *
   * @return a new extension instance, as {@code ServiceLoader} would create it
   */
  protected abstract T extension();

  /** The extension ID is lower-case kebab case. */
  @Test
  public void idIsKebabCase() {
    assertThat(extension().id()).as("extension id").matches(ID);
  }

  /** The declared SPI range parses as a version range. */
  @Test
  public void spiRangeIsParseable() {
    final String range = extension().spiRange();

    assertThatCode(() -> SpiVersionRange.parse(range))
        .as("spiRange %s", range)
        .doesNotThrowAnyException();
  }

  /** {@code init} accepts a context without settings. */
  @Test
  public void initToleratesEmptySettings() {
    final T extension = extension();

    assertThatCode(() -> extension.init(new ExtensionContext(extension.id(), Map.of())))
        .as("init with empty settings")
        .doesNotThrowAnyException();
  }
}
