package io.github.testotter.credentials.aws;

import java.lang.System.Logger.Level;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import software.amazon.awssdk.auth.credentials.DefaultCredentialsProvider;
import software.amazon.awssdk.auth.credentials.ProfileCredentialsProvider;
import software.amazon.awssdk.core.exception.SdkException;

/**
 * Loads keys through the AWS SDK v2: the default credential chain, or {@code
 * ProfileCredentialsProvider} for a named profile. Providers are kept per profile, so the SDK can
 * cache and refresh temporary credentials.
 */
final class SdkKeySource implements AwsKeySource {

  private static final System.Logger LOG = System.getLogger(SdkKeySource.class.getName());

  private final Map<String, AwsCredentialsProvider> providers = new ConcurrentHashMap<>();

  @Override
  public Optional<AwsKeys> load(final Optional<String> profile) {
    final AwsCredentialsProvider provider =
        providers.computeIfAbsent(profile.orElse(""), name -> create(profile));
    try {
      final AwsCredentials credentials = provider.resolveCredentials();
      final Optional<String> token =
          credentials instanceof AwsSessionCredentials session
              ? Optional.of(session.sessionToken())
              : Optional.empty();
      return Optional.of(
          new AwsKeys(credentials.accessKeyId(), credentials.secretAccessKey(), token));
    } catch (final SdkException e) {
      LOG.log(
          Level.DEBUG,
          "no AWS credentials from {0}: {1}",
          profile.map(name -> "profile " + name).orElse("the default chain"),
          e.getMessage());
      return Optional.empty();
    }
  }

  private static AwsCredentialsProvider create(final Optional<String> profile) {
    return profile
        .<AwsCredentialsProvider>map(ProfileCredentialsProvider::create)
        .orElseGet(() -> DefaultCredentialsProvider.builder().build());
  }
}
