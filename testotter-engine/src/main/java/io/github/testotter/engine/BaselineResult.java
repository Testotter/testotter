package io.github.testotter.engine;

import io.github.testotter.core.lock.Baseline;
import java.util.List;
import java.util.Objects;

/**
 * Result of {@link TestotterEngine#baseline}.
 *
 * @param baseline the written baseline
 * @param file the baseline file, relative to the project, with {@code /}
 * @param added the tests not in the previous baseline, sorted
 * @param removed the tests of the previous baseline that are gone, sorted
 */
public record BaselineResult(
    Baseline baseline, String file, List<String> added, List<String> removed) {

  /** Copies the lists. */
  public BaselineResult {
    Objects.requireNonNull(baseline, "baseline");
    Objects.requireNonNull(file, "file");
    added = List.copyOf(added);
    removed = List.copyOf(removed);
  }

  /**
   * Returns whether the operation failed.
   *
   * @return always false: a baseline can always be written
   */
  public boolean failed() {
    return false;
  }
}
