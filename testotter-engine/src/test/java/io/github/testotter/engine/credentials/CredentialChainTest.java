package io.github.testotter.engine.credentials;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.tck.CredentialProviderContract;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The chain asks its providers in order; it passes the credential provider contract. */
class CredentialChainTest extends CredentialProviderContract {

  private static final CredentialProvider FIRST =
      new EnvCredentialProvider(Map.of("SHARED", "from-first")::get);
  private static final CredentialProvider SECOND =
      new EnvCredentialProvider(Map.of("SHARED", "from-second", "ONLY_SECOND", "second")::get);

  @Override
  protected CredentialProvider extension() {
    return new CredentialChain(List.of(FIRST, SECOND));
  }

  @Override
  protected Optional<String> knownName() {
    return Optional.of("onlySecond");
  }

  @Test
  void theFirstNonEmptyAnswerWins() {
    final CredentialChain chain = new CredentialChain(List.of(FIRST, SECOND));

    assertThat(chain.resolve("shared")).map(Credential::secret).contains("from-first");
    assertThat(chain.resolve("onlySecond")).map(Credential::secret).contains("second");
    assertThat(chain.resolve("missing")).isEmpty();
  }

  @Test
  void anEmptyChainResolvesNothing() {
    assertThat(new CredentialChain(List.of()).resolve("anthropic.apiKey")).isEmpty();
  }
}
