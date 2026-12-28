package io.github.testotter.tck.trivial;

import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.tck.AgentAdapterContract;
import java.util.Map;
import java.util.Optional;

/** A trivial in-test agent adapter passes {@link AgentAdapterContract}. */
class TrivialAgentAdapterFactoryTest extends AgentAdapterContract {

  @Override
  protected AgentAdapterFactory extension() {
    return new TrivialAgent();
  }

  @Override
  protected Optional<Map<String, String>> unresponsiveSettings() {
    return Optional.of(Map.of("backend", "unresponsive"));
  }
}
