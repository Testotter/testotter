package io.github.testotter.tck;

import io.github.testotter.spi.agent.AgentAdapterFactory;

/**
 * Contract for a {@link AgentAdapterFactory} (LLD §29). For now it holds only the generic checks of
 * {@link ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class AgentAdapterContract extends ExtensionContract<AgentAdapterFactory> {

  /** Creates the contract. */
  protected AgentAdapterContract() {
    super();
  }

  /**
   * Returns the agent adapter factory under test.
   *
   * @return the factory under test
   */
  @Override
  protected abstract AgentAdapterFactory extension();
}
