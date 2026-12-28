package io.github.testotter.generate.orchestrate;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Optional;

/** A credential provider that knows no credential. */
final class NoCredentials implements CredentialProvider {

  @Override
  public String id() {
    return "none";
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
