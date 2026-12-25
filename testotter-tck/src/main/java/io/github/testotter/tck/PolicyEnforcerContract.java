package io.github.testotter.tck;

import io.github.testotter.spi.policy.PolicyEnforcer;

/**
 * Contract for a {@link PolicyEnforcer} (LLD §29). For now it holds only the generic checks of
 * {@link ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class PolicyEnforcerContract extends ExtensionContract<PolicyEnforcer> {

  /** Creates the contract. */
  protected PolicyEnforcerContract() {
    super();
  }

  /**
   * Returns the policy enforcer under test.
   *
   * @return the policy enforcer under test
   */
  @Override
  protected abstract PolicyEnforcer extension();
}
