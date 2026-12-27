package io.github.testotter.engine.credentials;

import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.tck.CredentialProviderContract;
import java.util.Map;
import java.util.Optional;

/** The built-in {@code env} provider passes its contract. */
class EnvCredentialProviderContractTest extends CredentialProviderContract {

  @Override
  protected CredentialProvider extension() {
    return new EnvCredentialProvider(Map.of("ANTHROPIC_API_KEY", "sk-contract")::get);
  }

  @Override
  protected Optional<String> knownName() {
    return Optional.of("anthropic.apiKey");
  }
}
