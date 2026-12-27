package io.github.testotter.engine;

/** A component of {@code inputsHash} (LLD §8) that changed since a clause was locked. */
public enum ImpactCause {
  /** The effective steering. */
  STEERING,
  /** The subject, or the driver and probes. */
  SUBJECT,
  /** The support code. */
  SUPPORT,
  /** The prompt template. */
  TEMPLATE,
  /** The pending flag: reported when no stored component changed. */
  PENDING
}
