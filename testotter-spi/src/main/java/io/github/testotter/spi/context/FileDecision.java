package io.github.testotter.spi.context;

import java.util.Objects;

/** Decision of a {@link ContextPolicy} on one file: allow, or deny with a reason (LLD §23.3). */
public sealed interface FileDecision permits FileDecision.Allow, FileDecision.Deny {

  /**
   * Returns the allowing decision.
   *
   * @return the allowing decision
   */
  static FileDecision allow() {
    return Allow.INSTANCE;
  }

  /**
   * Returns a refusing decision.
   *
   * @param reason why the request is refused, shown to the user
   * @return the refusing decision
   */
  static FileDecision deny(final String reason) {
    return new Deny(reason);
  }

  /** The request is allowed. */
  record Allow() implements FileDecision {
    private static final Allow INSTANCE = new Allow();
  }

  /**
   * The request is refused.
   *
   * @param reason why the request is refused, shown to the user
   */
  record Deny(String reason) implements FileDecision {

    /** Rejects a missing or blank reason. */
    public Deny {
      Objects.requireNonNull(reason, "reason");
      if (reason.isBlank()) {
        throw new IllegalArgumentException("a refusal needs a reason");
      }
    }
  }
}
