package io.github.testotter.generate.context;

import io.github.testotter.spi.context.ContextPolicy;
import java.util.Optional;

/** Context policies for tests outside this package. */
public final class TestPolicies {

  private TestPolicies() {}

  /**
   * A policy that blocks every context.
   *
   * @param id the policy ID
   * @param reason the block reason
   * @return the policy
   */
  public static ContextPolicy blocking(final String id, final String reason) {
    return new TestPolicy(id, Optional.empty(), "", Optional.of(reason));
  }
}
