package io.github.testotter.agent.anthropic;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.tck.AgentAdapterContract;
import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;

/** The {@code anthropic} adapter against a local stub passes {@link AgentAdapterContract}. */
class AnthropicAgentAdapterContractTest extends AgentAdapterContract {

  private StubMessagesApi stub;

  @BeforeEach
  void startStub() throws IOException {
    stub = new StubMessagesApi();
  }

  @AfterEach
  void stopStub() {
    stub.close();
  }

  @Override
  protected AgentAdapterFactory extension() {
    return new AnthropicAgentAdapterFactory();
  }

  @Override
  protected Map<String, String> settings() {
    return Map.of("model", "claude-opus-5-6", "baseUrl", stub.baseUrl());
  }

  @Override
  protected Optional<Map<String, String>> unresponsiveSettings() {
    return Optional.of(Map.of("model", "claude-opus-5-6", "baseUrl", stub.baseUrl() + "/hang"));
  }

  @Override
  protected void assertResourcesReleased(final AgentAdapter adapter) {
    assertThat(((AnthropicAgentAdapter) adapter).released()).as("HTTP client terminated").isTrue();
  }
}
