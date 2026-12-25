package io.github.testotter.tck;

import io.github.testotter.spi.guardrail.GuardrailRule;

/**
 * Contract for a {@link GuardrailRule} (LLD §29). For now it holds only the generic checks of
 * {@link ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class GuardrailRuleContract extends ExtensionContract<GuardrailRule> {

  /** Creates the contract. */
  protected GuardrailRuleContract() {
    super();
  }

  /**
   * Returns the guardrail rule under test.
   *
   * @return the guardrail rule under test
   */
  @Override
  protected abstract GuardrailRule extension();
}
