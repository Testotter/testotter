package io.github.testotter.engine;

import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.lint.Severity;
import java.util.List;
import java.util.Objects;

/**
 * Result of {@link TestotterEngine#lint}.
 *
 * @param findings the findings, after fixes when fixing
 * @param fixedSpecs the specs whose files were fixed, by path
 * @param json the {@code lint.json} document
 */
public record LintResult(List<LintFinding> findings, List<String> fixedSpecs, String json) {

  /** Copies the lists. */
  public LintResult {
    findings = List.copyOf(findings);
    fixedSpecs = List.copyOf(fixedSpecs);
    Objects.requireNonNull(json, "json");
  }

  /**
   * Returns whether a finding is an error.
   *
   * @return true if any finding has severity error
   */
  public boolean failed() {
    return findings.stream().anyMatch(finding -> finding.severity() == Severity.ERROR);
  }
}
