package io.github.testotter.spi.guardrail;

import java.util.Objects;
import java.util.Optional;

/**
 * One guardrail violation, fed back to the agent on retry (LLD §10.4).
 *
 * @param ruleId the rule ID
 * @param message what is wrong and how to fix it
 * @param line the 1-based line in the generated file, if known
 */
public record GuardrailViolation(String ruleId, String message, Optional<Integer> line) {
  /** Rejects missing components and copies the collections. */
  public GuardrailViolation {
    Objects.requireNonNull(ruleId, "ruleId");
    Objects.requireNonNull(message, "message");
    Objects.requireNonNull(line, "line");
  }
}
