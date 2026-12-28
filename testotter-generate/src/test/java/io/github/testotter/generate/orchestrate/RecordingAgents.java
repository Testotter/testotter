package io.github.testotter.generate.orchestrate;

import io.github.testotter.agent.scripted.ScriptedAgentAdapterFactory;
import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** The scripted adapter, recording every request it gets. */
final class RecordingAgents implements AgentAdapterFactory {

  final List<AgentRequest> requests = new ArrayList<>();
  private final ScriptedAgentAdapterFactory scripted = new ScriptedAgentAdapterFactory();

  @Override
  public String id() {
    return scripted.id();
  }

  @Override
  public String spiRange() {
    return scripted.spiRange();
  }

  @Override
  public AgentAdapter create(
      final Map<String, String> settings, final CredentialProvider credentials) {
    return new Recording(scripted.create(settings, credentials), requests);
  }

  /** The user prompt of every request, in order. */
  List<String> userPrompts() {
    return requests.stream().map(AgentRequest::userPrompt).toList();
  }

  /** An adapter that records each request before its delegate answers it. */
  private record Recording(AgentAdapter delegate, List<AgentRequest> requests)
      implements AgentAdapter {
    @Override
    public String id() {
      return delegate.id();
    }

    @Override
    public AgentKind kind() {
      return delegate.kind();
    }

    @Override
    public AgentResponse generate(final AgentRequest request) throws AgentException {
      requests.add(request);
      return delegate.generate(request);
    }

    @Override
    public void close() {
      delegate.close();
    }
  }
}
