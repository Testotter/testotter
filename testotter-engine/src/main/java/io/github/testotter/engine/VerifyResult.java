package io.github.testotter.engine;

import io.github.testotter.core.verify.VerifyReport;
import java.util.List;
import java.util.Objects;

/**
 * Result of {@link TestotterEngine#verify}.
 *
 * @param report the judged verdicts
 * @param invalidSpecs the specs that cannot be parsed, by path; lint reports why (LLD §17)
 * @param json the {@code verify.json} document
 */
public record VerifyResult(VerifyReport report, List<String> invalidSpecs, String json) {

  /** Copies the list. */
  public VerifyResult {
    Objects.requireNonNull(report, "report");
    invalidSpecs = List.copyOf(invalidSpecs);
    Objects.requireNonNull(json, "json");
  }

  /**
   * Returns whether verification failed.
   *
   * @return true if a verdict fails or a spec cannot be parsed
   */
  public boolean failed() {
    return report.failed() || !invalidSpecs.isEmpty();
  }
}
