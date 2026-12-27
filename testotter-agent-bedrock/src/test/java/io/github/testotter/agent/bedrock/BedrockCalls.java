package io.github.testotter.agent.bedrock;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.TransportRetry;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import software.amazon.awssdk.auth.credentials.AwsCredentials;

/** Runs requests against a fake client with a retry helper that does not sleep. */
final class BedrockCalls {

  static final String KEYS =
      "{\"accessKeyId\":\"AKIATEST\",\"secretAccessKey\":\"test-secret\","
          + "\"sessionToken\":\"test-token\"}";

  final FakeBedrock fake = new FakeBedrock();
  final List<Duration> sleeps = new ArrayList<>();
  final List<AwsCredentials> resolvedKeys = new ArrayList<>();
  String systemPrompt = "sys";

  AgentResponse generate(final Map<String, String> settings) throws AgentException {
    return generate(settings, Keys.fixed(KEYS));
  }

  AgentResponse generate(final Map<String, String> settings, final CredentialProvider credentials)
      throws AgentException {
    final BedrockAgentAdapterFactory factory =
        new BedrockAgentAdapterFactory(
            new TransportRetry(sleeps::add, Clock.systemUTC()),
            (adapterSettings, keys) -> {
              fake.onCall(() -> resolvedKeys.add(keys.resolveCredentials()));
              return fake;
            });
    try (AgentAdapter adapter = factory.create(settings, credentials)) {
      return adapter.generate(
          new AgentRequest(
              systemPrompt,
              "user prompt",
              Path.of("w"),
              Path.of("w/Out.java"),
              4096,
              Duration.ofSeconds(20),
              Map.of()));
    }
  }
}
