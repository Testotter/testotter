package io.github.testotter.credentials.aws;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Optional;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;

class AwsCredentialProviderTest {

  private final FixedKeys keys = new FixedKeys(Optional.of(FixedKeys.TEMPORARY));
  private final AwsCredentialProvider provider = new AwsCredentialProvider(keys);

  @Test
  void theDefaultNameUsesTheDefaultChainAndReturnsJson() {
    assertThat(provider.resolve("aws.default"))
        .contains(
            new Credential(
                "aws.default",
                "{\"accessKeyId\":\"AKIATEST\",\"secretAccessKey\":\"test-secret-key\","
                    + "\"sessionToken\":\"test-session-token\"}"));
    assertThat(keys.requests).containsExactly(Optional.empty());
  }

  @Test
  void aProfileNameUsesTheNamedProfile() {
    assertThat(provider.resolve("aws.profile.ci-deploy")).isPresent();
    assertThat(keys.requests).containsExactly(Optional.of("ci-deploy"));
  }

  @Test
  void otherNamesResolveToEmptyWithoutAskingTheSdk() {
    assertThat(provider.resolve("anthropic.apiKey")).isEmpty();
    assertThat(provider.resolve("aws.profile.")).isEmpty();
    assertThat(provider.resolve("aws.defaults")).isEmpty();
    assertThat(keys.requests).isEmpty();
  }

  @Test
  void credentialsTheSdkCannotFindResolveToEmpty() {
    assertThat(new AwsCredentialProvider(new FixedKeys(Optional.empty())).resolve("aws.default"))
        .isEmpty();
  }

  @Test
  void keysWithoutATokenAreEscapedJsonAndNeverShown() {
    final AwsKeys plain = new AwsKeys("AKIA\"1", "se\\cret\u0001", Optional.empty());

    assertThat(plain.toJson())
        .isEqualTo("{\"accessKeyId\":\"AKIA\\\"1\",\"secretAccessKey\":\"se\\\\cret\\u0001\"}");
    assertThat(plain.toString()).doesNotContain("AKIA").doesNotContain("cret");
  }

  @Test
  void runsAfterTheEnvProviderAndIsDiscovered() {
    assertThat(provider.order()).isEqualTo(100);
    assertThat(provider.id()).isEqualTo("aws");
    assertThat(provider).hasToString("aws credential provider");
    assertThat(ServiceLoader.load(CredentialProvider.class).stream())
        .extracting(ServiceLoader.Provider::type)
        .contains(AwsCredentialProvider.class);
  }
}
