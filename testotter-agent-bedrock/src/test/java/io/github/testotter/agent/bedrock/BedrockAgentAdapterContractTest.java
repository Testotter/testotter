package io.github.testotter.agent.bedrock;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.TransportRetry;
import io.github.testotter.tck.AgentAdapterContract;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The {@code bedrock} adapter with a fake client passes {@link AgentAdapterContract}. The canary
 * secret is wrapped in the JSON form of AWS keys.
 */
class BedrockAgentAdapterContractTest extends AgentAdapterContract {

  private final List<FakeBedrock> clients = new ArrayList<>();

  @Override
  protected AgentAdapterFactory extension() {
    return new BedrockAgentAdapterFactory(
        new TransportRetry(),
        (settings, credentials) -> {
          credentials.resolveCredentials();
          final FakeBedrock client = new FakeBedrock();
          clients.add(client);
          return client;
        });
  }

  @Override
  protected io.github.testotter.spi.credentials.CredentialProvider credentials() {
    return Keys.wrapping(super.credentials());
  }

  @Override
  protected Map<String, String> settings() {
    return Keys.settings("global.anthropic.claude-opus-5-6");
  }

  @Override
  protected Optional<Map<String, String>> unresponsiveSettings() {
    return Optional.of(Keys.settings("hang"));
  }

  @Override
  protected void assertResourcesReleased(final AgentAdapter adapter) {
    assertThat(clients).isNotEmpty().allMatch(FakeBedrock::closed);
  }
}
