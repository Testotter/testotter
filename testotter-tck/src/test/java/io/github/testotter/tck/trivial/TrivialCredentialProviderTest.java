package io.github.testotter.tck.trivial;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.tck.CredentialProviderContract;
import java.util.Optional;

/** A trivial credential provider passes {@link CredentialProviderContract}. */
class TrivialCredentialProviderTest extends CredentialProviderContract {

  @Override
  protected CredentialProvider extension() {
    return new Trivial();
  }

  private static final class Trivial implements CredentialProvider {
    @Override
    public String id() {
      return "trivial-credential-provider";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public Optional<Credential> resolve(final String name) {
      return Optional.empty();
    }
  }
}
