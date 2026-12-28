package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.agent.AgentAdapterFactory;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;

class ClaudeCodeAgentAdapterFactoryTest {

  @Test
  void theFactoryIsRegisteredWithItsIdAndSpiRange() {
    assertThat(ServiceLoader.load(AgentAdapterFactory.class).stream())
        .map(ServiceLoader.Provider::get)
        .filteredOn(f -> f instanceof ClaudeCodeAgentAdapterFactory)
        .singleElement()
        .satisfies(f -> {
          assertThat(f.id()).isEqualTo("claude-code");
          assertThat(f.spiRange()).isEqualTo("[0.1,1.0)");
        });
  }
}
