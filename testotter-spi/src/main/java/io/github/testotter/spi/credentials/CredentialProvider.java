package io.github.testotter.spi.credentials;

import io.github.testotter.spi.TestotterExtension;
import java.util.Optional;

/**
 * Supplies credentials by name, such as {@code anthropic.apiKey} or {@code aws.default} (LLD
 * §23.7). Providers are asked in {@link #order()}; the first non-empty answer wins.
 */
public interface CredentialProvider extends TestotterExtension {

  /**
   * Resolves a credential.
   *
   * @param name the credential name
   * @return the credential, or empty if this provider does not know the name
   */
  Optional<Credential> resolve(String name);
}
