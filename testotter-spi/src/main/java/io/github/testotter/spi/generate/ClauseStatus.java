package io.github.testotter.spi.generate;

/** Outcome of generating one clause (LLD §10.2, §10.7). */
public enum ClauseStatus {
  /** The test was accepted, written and locked. */
  ACCEPTED,
  /** The agent asked questions; nothing was written. */
  AMBIGUOUS,
  /** Validation failed after the last attempt, or the agent could not implement it. */
  FAILED,
  /** Not attempted, for example because the budget ran out. */
  SKIPPED,
  /** A context policy blocked the generation unit. */
  BLOCKED_BY_POLICY
}
