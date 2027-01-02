package io.github.testotter.agent.bedrock;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.TransportRetry;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Map;
import java.util.Objects;

/**
 * Creates the {@code bedrock} adapter (LLD §14.1): Amazon Bedrock's Converse API through the AWS
 * SDK v2. Settings: {@code model} and {@code region} (required), {@code credential} (default {@code
 * aws.default}), {@code endpoint}, {@code temperature}, {@code inputUsdPerMTok} and {@code
 * outputUsdPerMTok} (required).
 */
public final class BedrockAgentAdapterFactory implements AgentAdapterFactory {

  /** The adapter ID. */
  public static final String EXTENSION_ID = "bedrock";

  private final TransportRetry retry;
  private final BedrockClients clients;

  /** Creates the factory; called by {@code ServiceLoader}. */
  public BedrockAgentAdapterFactory() {
    this(new TransportRetry(), BedrockClients::sdk);
  }

  /**
   * Creates the factory with another retry helper and client factory, for tests.
   *
   * @param retry the transport retry helper
   * @param clients creates the Bedrock Runtime clients
   */
  BedrockAgentAdapterFactory(final TransportRetry retry, final BedrockClients clients) {
    this.retry = Objects.requireNonNull(retry, "retry");
    this.clients = Objects.requireNonNull(clients, "clients");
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
   * @param credentials the credential chain that resolves the AWS keys on every call
   * @return a new adapter
   * @throws io.github.testotter.model.TestotterException {@code TOE-801} for a missing or invalid
   *     setting, {@code TOE-802} without prices
   */
  @Override
  public AgentAdapter create(
      final Map<String, String> settings, final CredentialProvider credentials) {
    return new BedrockAgentAdapter(
        BedrockSettings.parse(settings),
        Objects.requireNonNull(credentials, "credentials"),
        retry,
        clients);
  }
}
