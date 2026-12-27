package io.github.testotter.tck.trivial;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.tck.CredentialProviderContract;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** {@link CredentialProviderContract} fails broken extensions. */
// These tests call the contract checks directly to prove that each one fails on a broken extension.
@SuppressWarnings("JUnitMethodInvoked")
class CredentialContractFailureTest {

  @Test
  void aProviderResolvingEveryNameFails() {
    final CredentialProviderContract contract =
        credentials(
            new TrivialCredentialProviderTest.OneCredential() {
              @Override
              public Optional<Credential> resolve(final String name) {
                return Optional.of(new Credential(name, "any"));
              }
            });

    assertThatThrownBy(contract::unknownNamesAreEmpty).isInstanceOf(AssertionError.class);
  }

  @Test
  void aProviderShowingTheSecretFails() {
    final CredentialProviderContract contract =
        credentials(
            new TrivialCredentialProviderTest.OneCredential() {
              @Override
              public String toString() {
                return "provider with trivial-secret";
              }
            });

    assertThatThrownBy(contract::secretsAreNotInToString).isInstanceOf(AssertionError.class);
  }

  @Test
  void aKnownNameThatDoesNotResolveFails() {
    final CredentialProviderContract contract =
        credentials(
            new TrivialCredentialProviderTest.OneCredential() {
              @Override
              public Optional<Credential> resolve(final String name) {
                return Optional.empty();
              }
            });

    assertThatThrownBy(contract::secretsAreNotInToString).isInstanceOf(AssertionError.class);
  }

  private static CredentialProviderContract credentials(final CredentialProvider provider) {
    return new CredentialProviderContract() {
      @Override
      protected CredentialProvider extension() {
        return provider;
      }

      @Override
      protected Optional<String> knownName() {
        return Optional.of("trivial.apiKey");
      }
    };
  }
}
