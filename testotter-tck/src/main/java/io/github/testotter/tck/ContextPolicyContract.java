package io.github.testotter.tck;

import io.github.testotter.spi.context.ContextPolicy;

/**
 * Contract for a {@link ContextPolicy} (LLD §29). For now it holds only the generic checks of
 * {@link ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class ContextPolicyContract extends ExtensionContract<ContextPolicy> {

  /** Creates the contract. */
  protected ContextPolicyContract() {
    super();
  }

  /**
   * Returns the context policy under test.
   *
   * @return the context policy under test
   */
  @Override
  protected abstract ContextPolicy extension();
}
