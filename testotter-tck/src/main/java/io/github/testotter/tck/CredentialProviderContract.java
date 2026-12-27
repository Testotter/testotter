package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/**
 * Contract for a {@link CredentialProvider} (LLD §29): unknown names resolve to empty, and a
 * resolved secret never appears in {@code toString()} of the credential or the provider.
 */
// The checks are public: they are API that extension projects inherit from another package.
@SuppressWarnings("PMD.JUnitJupiterTestShouldBePackagePrivate")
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

  /**
   * Returns a credential name the provider does not know.
   *
   * @return by default {@code testotter-tck.unknown-credential}
   */
  protected String unknownName() {
    return "testotter-tck.unknown-credential";
  }

  /**
   * Returns a credential name the provider resolves, to check that its secret stays hidden.
   *
   * @return the name, or empty (the default) if the provider resolves nothing in the test
   */
  protected Optional<String> knownName() {
    return Optional.empty();
  }

  /** An unknown name resolves to empty. */
  @Test
  public void unknownNamesAreEmpty() {
    assertThat(initialised().resolve(unknownName())).as("resolve(%s)", unknownName()).isEmpty();
  }

  /** A resolved secret is not shown by {@code toString()}. */
  @Test
  public void secretsAreNotInToString() {
    final CredentialProvider provider = initialised();
    for (final String name : knownName().stream().toList()) {
      final Optional<Credential> credential = provider.resolve(name);
      assertThat(credential).as("resolve(%s)", name).isPresent();
      final String secret = credential.orElseThrow().secret();
      assertThat(credential.orElseThrow().toString()).as("credential").doesNotContain(secret);
      assertThat(provider.toString()).as("provider").doesNotContain(secret);
    }
  }

  private CredentialProvider initialised() {
    final CredentialProvider provider = extension();
    provider.init(new ExtensionContext(provider.id(), Map.of()));
    return provider;
  }
}
