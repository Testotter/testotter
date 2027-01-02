package io.github.testotter.agent.scripted;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/**
 * Creates the {@code scripted} adapter (LLD §14.1), which replays canned responses instead of
 * calling a model. Setting {@code dir} (default {@value #DEFAULT_DIR}) is the directory of the
 * scripts; a relative directory is resolved against the request's working directory.
 */
public final class ScriptedAgentAdapterFactory implements AgentAdapterFactory {

  /** The adapter ID. */
  public static final String EXTENSION_ID = "scripted";

  /** The default script directory. */
  public static final String DEFAULT_DIR = "src/test/resources/scripted";

  /** Creates the factory; called by {@code ServiceLoader}. */
  public ScriptedAgentAdapterFactory() {
    // No state.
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
   * Creates an adapter reading the scripts of setting {@code dir}. The adapter needs no
   * credentials.
   *
   * @param settings the adapter settings
   * @param credentials not used
   * @return a new adapter
   */
  @Override
  public AgentAdapter create(
      final Map<String, String> settings, final CredentialProvider credentials) {
    Objects.requireNonNull(credentials, "credentials");
    return new ScriptedAgentAdapter(Path.of(settings.getOrDefault("dir", DEFAULT_DIR)));
  }
}
