package io.github.testotter.tck;

import io.github.testotter.spi.steering.SteeringSource;

/**
 * Contract for a {@link SteeringSource} (LLD §29). For now it holds only the generic checks of
 * {@link ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class SteeringSourceContract extends ExtensionContract<SteeringSource> {

  /** Creates the contract. */
  protected SteeringSourceContract() {
    super();
  }

  /**
   * Returns the steering source under test.
   *
   * @return the steering source under test
   */
  @Override
  protected abstract SteeringSource extension();
}
