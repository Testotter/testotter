package io.github.testotter.engine.credentials;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The credential providers as one provider (LLD §23.7): they are asked in the given order, and the
 * first non-empty answer wins. Agent adapters receive the chain through {@code
 * GenerationEnvironment.credentials()}.
 */
public final class CredentialChain implements CredentialProvider {

  private final List<CredentialProvider> providers;

  /**
   * Creates the chain.
   *
   * @param providers the providers, in the order they are asked ({@code order()}, then ID, as
   *     {@code ExtensionRegistry.extensions} returns them)
   */
  public CredentialChain(final List<CredentialProvider> providers) {
    this.providers = List.copyOf(providers);
  }

  @Override
  public String id() {
    return "credential-chain";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public Optional<Credential> resolve(final String name) {
    Objects.requireNonNull(name, "name");
    for (final CredentialProvider provider : providers) {
      final Optional<Credential> credential = provider.resolve(name);
      if (credential.isPresent()) {
        return credential;
      }
    }
    return Optional.empty();
  }
}
