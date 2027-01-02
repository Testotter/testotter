package io.github.testotter.credentials.aws;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Objects;
import java.util.Optional;

/**
 * The built-in {@code aws} credential provider (LLD §23.7): {@code aws.default} resolves through
 * the AWS SDK v2 default credential chain, {@code aws.profile.<name>} through the named profile.
 * The secret is JSON: {@code {"accessKeyId":…,"secretAccessKey":…,"sessionToken":…}}, the token
 * only for temporary credentials. Other names, and credentials the SDK cannot find, resolve to
 * empty. AWS SDK classes are loaded only on the first {@code resolve} of an {@code aws.} name, so
 * discovering the provider loads none (§3.1).
 */
public final class AwsCredentialProvider implements CredentialProvider {

  /** The extension ID. */
  public static final String EXTENSION_ID = "aws";

  /** The name of the default credential chain. */
  public static final String DEFAULT = "aws.default";

  /** The prefix of named profiles. */
  public static final String PROFILE_PREFIX = "aws.profile.";

  private final AwsKeySource source;

  /** Creates the provider over the AWS SDK, as {@code ServiceLoader} does. */
  public AwsCredentialProvider() {
    this(profile -> Sdk.SOURCE.load(profile));
  }

  /**
   * Creates the provider over another key source, for tests.
   *
   * @param source loads the keys
   */
  AwsCredentialProvider(final AwsKeySource source) {
    this.source = Objects.requireNonNull(source, "source");
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  /**
   * Runs after the {@code env} provider (order 0), so an explicitly set variable wins.
   *
   * @return 100
   */
  @Override
  public int order() {
    return 100;
  }

  @Override
  public Optional<Credential> resolve(final String name) {
    final Optional<String> profile;
    if (DEFAULT.equals(name)) {
      profile = Optional.empty();
    } else if (name.startsWith(PROFILE_PREFIX) && name.length() > PROFILE_PREFIX.length()) {
      profile = Optional.of(name.substring(PROFILE_PREFIX.length()));
    } else {
      return Optional.empty();
    }
    return source.load(profile).map(keys -> new Credential(name, keys.toJson()));
  }

  @Override
  public String toString() {
    return "aws credential provider";
  }

  /** Holds the SDK source; the JVM loads it, and so the SDK, on first use only. */
  private static final class Sdk {
    static final AwsKeySource SOURCE = new SdkKeySource();
  }
}
