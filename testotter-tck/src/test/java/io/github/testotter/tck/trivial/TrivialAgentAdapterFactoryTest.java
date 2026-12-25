package io.github.testotter.tck.trivial;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.tck.AgentAdapterContract;
import java.util.Map;

/** A trivial agent adapter factory passes {@link AgentAdapterContract}. */
class TrivialAgentAdapterFactoryTest extends AgentAdapterContract {

  @Override
  protected AgentAdapterFactory extension() {
    return new Trivial();
  }

  private static final class Trivial implements AgentAdapterFactory {
    @Override
    public String id() {
      return "trivial-agent-adapter-factory";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public AgentAdapter create(
        final Map<String, String> settings, final CredentialProvider credentials) {
      throw new UnsupportedOperationException("not needed by the generic checks");
    }
  }
}
