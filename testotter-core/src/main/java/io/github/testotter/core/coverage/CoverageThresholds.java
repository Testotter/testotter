package io.github.testotter.core.coverage;

import io.github.testotter.model.TestotterException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * The coverage thresholds {@code coverage.minPassing} and {@code coverage.minStrong} (LLD §13,
 * §26).
 *
 * @param minPassing the minimum {@link CoverageReport#passingRatio()}, from 0 to 1
 * @param minStrong the minimum {@link CoverageReport#strongRatio()}, from 0 to 1
 */
public record CoverageThresholds(double minPassing, double minStrong) {

  /** Configuration key of {@link #minPassing}. */
  public static final String MIN_PASSING = "coverage.minPassing";

  /** Configuration key of {@link #minStrong}. */
  public static final String MIN_STRONG = "coverage.minStrong";

  /** Rejects ratios outside 0 to 1. */
  public CoverageThresholds {
    check(MIN_PASSING, minPassing);
    check(MIN_STRONG, minStrong);
  }

  /**
   * Returns the defaults of §26: no minimum.
   *
   * @return thresholds of 0
   */
  public static CoverageThresholds defaults() {
    return new CoverageThresholds(0.0, 0.0);
  }

  /**
   * Lists the ratios of a report below their minimum.
   *
   * @param report the report
   * @return the breaches, {@code minPassing} first; empty if the report meets both thresholds
   */
  public List<ThresholdBreach> breaches(final CoverageReport report) {
    final List<ThresholdBreach> breaches = new ArrayList<>();
    if (report.passingRatio() < minPassing) {
      breaches.add(new ThresholdBreach(MIN_PASSING, report.passingRatio(), minPassing));
    }
    if (report.strongRatio() < minStrong) {
      breaches.add(new ThresholdBreach(MIN_STRONG, report.strongRatio(), minStrong));
    }
    return breaches;
  }

  /**
   * Fails if a report is below a threshold.
   *
   * @param report the report
   * @throws TestotterException {@code TOE-502} naming every breached threshold
   */
  public void enforce(final CoverageReport report) {
    final List<ThresholdBreach> breaches = breaches(report);
    if (!breaches.isEmpty()) {
      throw new TestotterException(
          CoverageErrors.BELOW_THRESHOLD,
          "coverage below threshold: "
              + breaches.stream()
                  .map(breach ->
                      String.format(
                          Locale.ROOT,
                          "%s %.2f < %.2f",
                          breach.threshold(),
                          breach.ratio(),
                          breach.minimum()))
                  .collect(Collectors.joining(", ")),
          "add or fix the tests of the clauses below L2 (or L3), or lower the threshold");
    }
  }

  private static void check(final String key, final double ratio) {
    if (!(ratio >= 0.0 && ratio <= 1.0)) {
      throw new IllegalArgumentException(key + " must be between 0 and 1: " + ratio);
    }
  }
}
