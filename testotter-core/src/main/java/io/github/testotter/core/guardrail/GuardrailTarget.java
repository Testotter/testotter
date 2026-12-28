package io.github.testotter.core.guardrail;

import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import java.util.Objects;

/**
 * One target clause of a generated file, with its effective steering (LLD §7.2, §10.4).
 *
 * @param clause the clause
 * @param steering the effective steering of the clause
 */
public record GuardrailTarget(ClauseView clause, EffectiveSteeringView steering) {
  /** Rejects missing components. */
  public GuardrailTarget {
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(steering, "steering");
  }
}
