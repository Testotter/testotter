package io.github.testotter.spi.context;

import java.util.Objects;

/**
 * Decision of a {@link ContextPolicy} on a whole generation context: allow, or block with a reason
 * (LLD §23.3).
 */
public sealed interface ContextDecision permits ContextDecision.Allow, ContextDecision.Block {

  /**
   * Returns the allowing decision.
   *
   * @return the allowing decision
   */
  static ContextDecision allow() {
    return Allow.INSTANCE;
  }

  /**
   * Returns a refusing decision.
   *
   * @param reason why the request is refused, shown to the user
   * @return the refusing decision
   */
  static ContextDecision block(final String reason) {
    return new Block(reason);
  }

  /** The request is allowed. */
  record Allow() implements ContextDecision {
    private static final Allow INSTANCE = new Allow();
  }

  /**
   * The request is refused.
   *
   * @param reason why the request is refused, shown to the user
   */
  record Block(String reason) implements ContextDecision {

    /** Rejects a missing or blank reason. */
    public Block {
      Objects.requireNonNull(reason, "reason");
      if (reason.isBlank()) {
        throw new IllegalArgumentException("a refusal needs a reason");
      }
    }
  }
}
