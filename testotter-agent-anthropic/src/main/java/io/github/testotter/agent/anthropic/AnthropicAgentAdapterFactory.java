package io.github.testotter.agent.anthropic;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.TransportRetry;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Map;
import java.util.Objects;

/**
 * Creates the {@code anthropic} adapter (LLD §14.1): the Anthropic Messages API over {@code
 * java.net.http}. Settings: {@code model} (required), {@code credential} (default {@code
 * anthropic.apiKey}), {@code baseUrl} (default {@code https://api.anthropic.com}), {@code
 * maxTokens}, {@code effort}, {@code temperature}, {@code inputUsdPerMTok} and {@code
 * outputUsdPerMTok}.
 */
public final class AnthropicAgentAdapterFactory implements AgentAdapterFactory {

  /** The adapter ID. */
  public static final String EXTENSION_ID = "anthropic";

  private final TransportRetry retry;

  /** Creates the factory; called by {@code ServiceLoader}. */
  public AnthropicAgentAdapterFactory() {
    this(new TransportRetry());
  }

  /**
   * Creates the factory with another retry helper, for tests.
   *
   * @param retry the transport retry helper
   */
  AnthropicAgentAdapterFactory(final TransportRetry retry) {
    this.retry = Objects.requireNonNull(retry, "retry");
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  /**
   * Creates an adapter.
   *
   * @param settings the adapter settings
   * @param credentials the credential chain that resolves the API key on every call
   * @return a new adapter
   * @throws io.github.testotter.model.TestotterException {@code TOE-801} for a missing or invalid
   *     setting, {@code TOE-802} for a model without a price
   */
  @Override
  public AgentAdapter create(
      final Map<String, String> settings, final CredentialProvider credentials) {
    return new AnthropicAgentAdapter(
        AnthropicSettings.parse(settings),
        Objects.requireNonNull(credentials, "credentials"),
        retry);
  }
}
