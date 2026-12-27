package io.github.testotter.credentials.aws;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@link SdkKeySource} over the real AWS SDK, configured through system properties only: keys in
 * {@code aws.accessKeyId} and friends (first in the default chain), and profile files from {@code
 * aws.sharedCredentialsFile} and {@code aws.configFile}. No network is used.
 */
class SdkKeySourceTest {

  private static final List<String> PROPERTIES =
      List.of(
          "aws.accessKeyId",
          "aws.secretAccessKey",
          "aws.sessionToken",
          "aws.sharedCredentialsFile",
          "aws.configFile");

  private final Map<String, String> saved = new HashMap<>();

  @TempDir private Path dir;

  @BeforeEach
  void pointTheSdkAtTestFiles() throws IOException {
    for (final String property : PROPERTIES) {
      saved.put(property, System.getProperty(property));
    }
    final Path credentials = dir.resolve("credentials");
    Files.writeString(
        credentials,
        "[ci]\naws_access_key_id = AKIAPROFILE\naws_secret_access_key = profile-secret\n",
        StandardCharsets.UTF_8);
    Files.writeString(dir.resolve("config"), "", StandardCharsets.UTF_8);
    System.setProperty("aws.sharedCredentialsFile", credentials.toString());
    System.setProperty("aws.configFile", dir.resolve("config").toString());
  }

  @AfterEach
  void restoreProperties() {
    saved.forEach((property, value) -> {
      if (value == null) {
        System.clearProperty(property);
      } else {
        System.setProperty(property, value);
      }
    });
  }

  @Test
  void theDefaultChainReadsTemporaryKeys() {
    System.setProperty("aws.accessKeyId", "AKIASYSTEM");
    System.setProperty("aws.secretAccessKey", "system-secret");
    System.setProperty("aws.sessionToken", "system-token");

    assertThat(new SdkKeySource().load(Optional.empty()))
        .contains(new AwsKeys("AKIASYSTEM", "system-secret", Optional.of("system-token")));
  }

  @Test
  void theDiscoveredProviderResolvesProfilesThroughTheSdk() {
    assertThat(new AwsCredentialProvider().resolve("aws.profile.ci"))
        .hasValueSatisfying(
            credential -> assertThat(credential.secret()).contains("\"AKIAPROFILE\""));
  }

  @Test
  void aNamedProfileReadsLongTermKeysAndIsReused() {
    final SdkKeySource source = new SdkKeySource();

    assertThat(source.load(Optional.of("ci")))
        .contains(new AwsKeys("AKIAPROFILE", "profile-secret", Optional.empty()));
    assertThat(source.load(Optional.of("ci"))).isPresent();
  }

  @Test
  void anUnknownProfileResolvesToEmpty() {
    assertThat(new SdkKeySource().load(Optional.of("missing"))).isEmpty();
  }
}
