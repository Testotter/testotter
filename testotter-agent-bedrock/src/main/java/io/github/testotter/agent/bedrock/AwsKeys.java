package io.github.testotter.agent.bedrock;

import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.credentials.Credential;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.auth.credentials.AwsSessionCredentials;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Reads the AWS keys of a credential secret (LLD §23.7): {@code
 * {"accessKeyId":…,"secretAccessKey":…,"sessionToken":…}}, the token optional.
 */
final class AwsKeys {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private AwsKeys() {}

  /**
   * Converts a credential into AWS credentials.
   *
   * @param credential the resolved credential
   * @return the credentials
   * @throws AgentException if the secret is not the JSON form; the message never contains it
   */
  // The parser's message may quote the secret, so its exception is not kept as the cause.
  @SuppressWarnings("PMD.PreserveStackTrace")
  static AwsCredentials of(final Credential credential) throws AgentException {
    final JsonNode root;
    try {
      root = JSON.readTree(credential.secret());
    } catch (final JacksonException e) {
      throw malformed(credential);
    }
    final String id = text(root, "accessKeyId");
    final String secret = text(root, "secretAccessKey");
    final String token = text(root, "sessionToken");
    if (id.isEmpty() || secret.isEmpty()) {
      throw malformed(credential);
    }
    return token.isEmpty()
        ? AwsBasicCredentials.create(id, secret)
        : AwsSessionCredentials.create(id, secret, token);
  }

  private static String text(final JsonNode root, final String name) {
    final JsonNode value = root.path(name);
    return value.isString() ? value.asString() : "";
  }

  private static AgentException malformed(final Credential credential) {
    return new AgentException(
        "credential "
            + credential.name()
            + " is not AWS keys: expected {\"accessKeyId\", \"secretAccessKey\", \"sessionToken\"}",
        null);
  }
}
