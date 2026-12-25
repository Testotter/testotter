package io.github.testotter.tck;

import io.github.testotter.spi.lang.LanguageAdapter;

/**
 * Contract for a {@link LanguageAdapter} (LLD §29). For now it holds only the generic checks of
 * {@link ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class LanguageAdapterContract extends ExtensionContract<LanguageAdapter> {

  /** Creates the contract. */
  protected LanguageAdapterContract() {
    super();
  }

  /**
   * Returns the language adapter under test.
   *
   * @return the language adapter under test
   */
  @Override
  protected abstract LanguageAdapter extension();
}
