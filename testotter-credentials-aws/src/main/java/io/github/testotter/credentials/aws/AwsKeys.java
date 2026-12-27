package io.github.testotter.credentials.aws;

import java.util.Objects;
import java.util.Optional;

/**
 * AWS access keys, as the {@code aws} provider passes them in a {@code Credential} secret (LLD
 * §23.7).
 *
 * @param accessKeyId the access key ID
 * @param secretAccessKey the secret access key
 * @param sessionToken the session token of temporary credentials
 */
record AwsKeys(String accessKeyId, String secretAccessKey, Optional<String> sessionToken) {

  /** Rejects missing components. */
  AwsKeys {
    Objects.requireNonNull(accessKeyId, "accessKeyId");
    Objects.requireNonNull(secretAccessKey, "secretAccessKey");
    Objects.requireNonNull(sessionToken, "sessionToken");
  }

  /**
   * Returns the JSON form of the secret: {@code {"accessKeyId":…,"secretAccessKey":…}} plus {@code
   * "sessionToken"} for temporary credentials.
   *
   * @return compact JSON
   */
  String toJson() {
    final StringBuilder json = new StringBuilder(128);
    json.append("{\"accessKeyId\":");
    string(json, accessKeyId);
    json.append(",\"secretAccessKey\":");
    string(json, secretAccessKey);
    for (final String token : sessionToken.stream().toList()) {
      json.append(",\"sessionToken\":");
      string(json, token);
    }
    return json.append('}').toString();
  }

  private static void string(final StringBuilder json, final String value) {
    json.append('"');
    for (int i = 0; i < value.length(); i++) {
      final char c = value.charAt(i);
      if (c == '"' || c == '\\') {
        json.append('\\').append(c);
      } else if (c < 0x20) {
        json.append(String.format("\\u%04x", (int) c));
      } else {
        json.append(c);
      }
    }
    json.append('"');
  }

  /** Never shows the keys. */
  @Override
  public String toString() {
    return "AwsKeys[***]";
  }
}
