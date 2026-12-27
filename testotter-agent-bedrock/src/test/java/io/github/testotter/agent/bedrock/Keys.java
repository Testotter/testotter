package io.github.testotter.agent.bedrock;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;

/** Credential providers and settings for the tests. */
final class Keys {

  private Keys() {}

  /** Settings with region and prices. */
  static Map<String, String> settings(final String model, final String... extra) {
    final Map<String, String> settings = new HashMap<>();
    settings.put("model", model);
    settings.put("region", "eu-west-1");
    settings.put("inputUsdPerMTok", "4");
    settings.put("outputUsdPerMTok", "20");
    for (int i = 0; i < extra.length; i += 2) {
      settings.put(extra[i], extra[i + 1]);
    }
    return settings;
  }

  /** Resolves {@code aws.default} to a fixed secret. */
  static CredentialProvider fixed(final String secret) {
    return provider(name -> "aws.default".equals(name) ? secret : null);
  }

  /** Wraps the secrets of another provider in the JSON form of AWS keys. */
  static CredentialProvider wrapping(final CredentialProvider inner) {
    return provider(name ->
        inner
            .resolve(name)
            .map(c -> "{\"accessKeyId\":\"AKIATEST\",\"secretAccessKey\":\"" + c.secret() + "\"}")
            .orElse(null));
  }

  private static CredentialProvider provider(final Function<String, String> secrets) {
    return new CredentialProvider() {
      @Override
      public String id() {
        return "test-keys";
      }

      @Override
      public String spiRange() {
        return "[0.1,1.0)";
      }

      @Override
      public Optional<Credential> resolve(final String name) {
        return Optional.ofNullable(secrets.apply(name)).map(secret -> new Credential(name, secret));
      }
    };
  }
}
