package io.github.testotter.core.lint;

import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

/**
 * One lint finding (LLD §6).
 *
 * @param ruleId rule code, e.g. {@code TOL001}
 * @param severity error or warning
 * @param path repo-relative spec path with {@code /} separators
 * @param line 1-based line in the spec file
 * @param message human-readable description
 * @param fix the automatic fix, if the rule offers one
 */
public record LintFinding(
    String ruleId, Severity severity, String path, int line, String message, Optional<Fix> fix) {

  /** Report order: path, line, rule ID, message. */
  public static final Comparator<LintFinding> ORDER =
      Comparator.comparing(LintFinding::path)
          .thenComparingInt(LintFinding::line)
          .thenComparing(LintFinding::ruleId)
          .thenComparing(LintFinding::message);

  /** Rejects missing components. */
  public LintFinding {
    Objects.requireNonNull(ruleId, "ruleId");
    Objects.requireNonNull(severity, "severity");
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(message, "message");
    Objects.requireNonNull(fix, "fix");
  }
}
