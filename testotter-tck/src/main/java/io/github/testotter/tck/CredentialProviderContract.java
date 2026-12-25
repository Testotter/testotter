package io.github.testotter.tck;

import io.github.testotter.spi.credentials.CredentialProvider;

/**
 * Contract for a {@link CredentialProvider} (LLD §29). For now it holds only the generic checks of
 * {@link ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class CredentialProviderContract extends ExtensionContract<CredentialProvider> {

  /** Creates the contract. */
  protected CredentialProviderContract() {
    super();
  }

  /**
   * Returns the credential provider under test.
   *
   * @return the credential provider under test
   */
  @Override
  protected abstract CredentialProvider extension();
}
