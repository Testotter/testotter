package io.github.testotter.engine;

import io.github.testotter.core.coverage.CoverageReport;
import io.github.testotter.core.coverage.ThresholdBreach;
import java.util.List;
import java.util.Objects;

/**
 * Result of {@link TestotterEngine#coverage}.
 *
 * @param report the coverage per clause
 * @param breaches the breached {@code coverage.minPassing} and {@code coverage.minStrong}
 *     thresholds
 * @param json the {@code coverage.json} document
 */
public record CoverageResult(CoverageReport report, List<ThresholdBreach> breaches, String json) {

  /** Copies the list. */
  public CoverageResult {
    Objects.requireNonNull(report, "report");
    breaches = List.copyOf(breaches);
    Objects.requireNonNull(json, "json");
  }

  /**
   * Returns whether a threshold is breached.
   *
   * @return true if coverage is below a threshold
   */
  public boolean failed() {
    return !breaches.isEmpty();
  }
}
