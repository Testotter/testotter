package io.github.testotter.agent.anthropic;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.TransportRetry;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Runs requests against a stub with a retry helper that does not sleep. */
final class Calls {

  static final String KEY = "sk-ant-test-key";

  final List<Duration> sleeps = new ArrayList<>();
  private final StubMessagesApi stub;

  Calls(final StubMessagesApi stub) {
    this.stub = stub;
  }

  /** Settings for the stub plus extra ones. */
  Map<String, String> settings(final String... extra) {
    final Map<String, String> settings = new HashMap<>();
    settings.put("model", "claude-opus-5-6");
    settings.put("baseUrl", stub.baseUrl());
    for (int i = 0; i < extra.length; i += 2) {
      settings.put(extra[i], extra[i + 1]);
    }
    return settings;
  }

  /** One call with the settings and a request of 4096 output tokens. */
  AgentResponse generate(final Map<String, String> settings) throws AgentException {
    return generate(settings, credentials(KEY));
  }

  AgentResponse generate(final Map<String, String> settings, final CredentialProvider credentials)
      throws AgentException {
    final TransportRetry retry = new TransportRetry(sleeps::add, Clock.systemUTC());
    try (AgentAdapter adapter =
        new AnthropicAgentAdapterFactory(retry).create(settings, credentials)) {
      return adapter.generate(
          new AgentRequest(
              "You write tests.",
              "Write one.",
              Path.of("work"),
              Path.of("work/Out.java"),
              4096,
              Duration.ofSeconds(20),
              Map.of()));
    }
  }

  /** Resolves {@code anthropic.apiKey} only. */
  static CredentialProvider credentials(final String key) {
    return new CredentialProvider() {
      @Override
      public String id() {
        return "test-credentials";
      }

      @Override
      public String spiRange() {
        return "[0.1,1.0)";
      }

      @Override
      public Optional<Credential> resolve(final String name) {
        return "anthropic.apiKey".equals(name)
            ? Optional.of(new Credential(name, key))
            : Optional.empty();
      }
    };
  }
}
