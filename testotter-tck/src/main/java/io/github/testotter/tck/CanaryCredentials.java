package io.github.testotter.tck;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Objects;
import java.util.Optional;

/** Resolves every name to one secret, which its {@code toString()} does not show (LLD §14.2). */
final class CanaryCredentials implements CredentialProvider {

  private final String secret;

  CanaryCredentials(final String secret) {
    this.secret = Objects.requireNonNull(secret, "secret");
  }

  @Override
  public String id() {
    return "testotter-tck-canary";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public Optional<Credential> resolve(final String name) {
    return Optional.of(new Credential(name, secret));
  }

  @Override
  public String toString() {
    return "testotter-tck-canary credentials";
  }
}
