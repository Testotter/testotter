package io.github.testotter.spi.policy;

import java.util.Objects;

/** Decision of a {@link PolicyEnforcer}: allow, or deny with a reason (LLD §28.1). */
public sealed interface PolicyDecision permits PolicyDecision.Allow, PolicyDecision.Deny {

  /**
   * Returns the allowing decision.
   *
   * @return the allowing decision
   */
  static PolicyDecision allow() {
    return Allow.INSTANCE;
  }

  /**
   * Returns a refusing decision.
   *
   * @param reason why the request is refused, shown to the user
   * @return the refusing decision
   */
  static PolicyDecision deny(final String reason) {
    return new Deny(reason);
  }

  /** The request is allowed. */
  record Allow() implements PolicyDecision {
    private static final Allow INSTANCE = new Allow();
  }

  /**
   * The request is refused.
   *
   * @param reason why the request is refused, shown to the user
   */
  record Deny(String reason) implements PolicyDecision {

    /** Rejects a missing or blank reason. */
    public Deny {
      Objects.requireNonNull(reason, "reason");
      if (reason.isBlank()) {
        throw new IllegalArgumentException("a refusal needs a reason");
      }
    }
  }
}
