package io.github.testotter.tck.trivial;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.tck.CredentialProviderContract;
import java.util.Optional;

/** A provider that resolves nothing passes {@link CredentialProviderContract} with its defaults. */
class EmptyCredentialProviderTest extends CredentialProviderContract {

  @Override
  protected CredentialProvider extension() {
    return new TrivialCredentialProviderTest.OneCredential() {
      @Override
      public Optional<Credential> resolve(final String name) {
        return Optional.empty();
      }
    };
  }
}
