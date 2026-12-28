package io.github.testotter.agent.scripted;

import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.tck.AgentAdapterContract;
import java.net.URISyntaxException;
import java.nio.file.Path;
import java.util.Map;
import java.util.Objects;

/** The {@code scripted} adapter passes {@link AgentAdapterContract}. */
class ScriptedAgentAdapterContractTest extends AgentAdapterContract {

  @Override
  protected AgentAdapterFactory extension() {
    return new ScriptedAgentAdapterFactory();
  }

  @Override
  protected Map<String, String> settings() {
    try {
      final Path dir =
          Path.of(
                  Objects.requireNonNull(getClass().getResource("/scripted/TCK-001.1.json"))
                      .toURI())
              .getParent();
      return Map.of("dir", dir.toString());
    } catch (final URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }
}
