package io.github.testotter.agent.claudecode;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Map;
import java.util.Objects;

/**
 * Creates the {@code claude-code} adapter (LLD §14.1): the Claude Code CLI in non-interactive print
 * mode. Settings: {@code model} (required), {@code command} (default {@code claude}), {@code
 * allowedTools} (default {@code Read,Write,Edit,Glob,Grep}), {@code bare} (default {@code true}),
 * {@code maxTurns} (default 20), {@code maxBudgetUsd}, {@code passEnv}, {@code credential} and
 * {@code extraArgs}.
 */
public final class ClaudeCodeAgentAdapterFactory implements AgentAdapterFactory {

  /** The adapter ID. */
  public static final String EXTENSION_ID = "claude-code";

  private final Map<String, String> environment;
  private final Platform platform;

  /**
   * Creates the factory; called by {@code ServiceLoader}. The CLI gets only the allowlisted
   * variables of this process's environment.
   */
  public ClaudeCodeAgentAdapterFactory() {
    this(System.getenv(), Platform.current());
  }

  /**
   * Creates the factory with another environment and platform, for tests.
   *
   * @param environment the environment the CLI's variables are taken from
   * @param platform the platform
   */
  ClaudeCodeAgentAdapterFactory(final Map<String, String> environment, final Platform platform) {
    this.environment = Map.copyOf(Objects.requireNonNull(environment, "environment"));
    this.platform = Objects.requireNonNull(platform, "platform");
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
   * @param credentials the credential chain, asked on every call for the API key named by the
   *     settings
   * @return a new adapter
   * @throws io.github.testotter.model.TestotterException {@code TOE-801} for a missing or invalid
   *     setting
   */
  @Override
  public AgentAdapter create(
      final Map<String, String> settings, final CredentialProvider credentials) {
    return new ClaudeCodeAgentAdapter(
        ClaudeCodeSettings.parse(settings),
        Objects.requireNonNull(credentials, "credentials"),
        environment,
        platform);
  }
}
