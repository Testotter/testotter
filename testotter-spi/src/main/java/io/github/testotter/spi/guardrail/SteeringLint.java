package io.github.testotter.spi.guardrail;

import java.util.Objects;

/**
 * A deterministic lint counterpart of a steering rule (LLD §7.1).
 *
 * @param ruleId the steering rule ID, such as {@code assertj.no-hamcrest}
 * @param check the check: {@code forbidImport}, {@code forbidCall}, {@code forbidAnnotation},
 *     {@code requireImport} or {@code maxTimeoutSeconds}
 * @param argument the check argument, such as {@code org.hamcrest.*}
 */
public record SteeringLint(String ruleId, String check, String argument) {
  /** Rejects missing components and copies the collections. */
  public SteeringLint {
    Objects.requireNonNull(ruleId, "ruleId");
    Objects.requireNonNull(check, "check");
    Objects.requireNonNull(argument, "argument");
  }
}
