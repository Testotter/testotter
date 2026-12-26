package io.github.testotter.core.coverage;

import java.util.Objects;

/**
 * A coverage ratio below its configured minimum (LLD §13).
 *
 * @param threshold the configuration key, {@code coverage.minPassing} or {@code coverage.minStrong}
 * @param ratio the actual ratio
 * @param minimum the configured minimum
 */
public record ThresholdBreach(String threshold, double ratio, double minimum) {

  /** Rejects a missing key. */
  public ThresholdBreach {
    Objects.requireNonNull(threshold, "threshold");
  }
}
