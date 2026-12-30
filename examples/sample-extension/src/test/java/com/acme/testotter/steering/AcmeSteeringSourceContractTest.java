package com.acme.testotter.steering;

import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.tck.SteeringSourceContract;

/** The Acme steering source passes its contract. */
class AcmeSteeringSourceContractTest extends SteeringSourceContract {

  @Override
  protected SteeringSource extension() {
    return new AcmeSteeringSource();
  }
}
