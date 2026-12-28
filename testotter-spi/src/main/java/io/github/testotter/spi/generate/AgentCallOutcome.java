package io.github.testotter.spi.generate;

import java.util.Locale;

/** The outcome of one agent call, as recorded in the audit log (LLD §28.2). */
public enum AgentCallOutcome {
  /** The answer was accepted. */
  ACCEPTED,
  /** The answer failed validation and the unit is tried again. */
  RETRY,
  /** The agent asked questions. */
  AMBIGUOUS,
  /** The call or the last attempt failed. */
  FAILED;

  /**
   * Returns the name written to the audit record.
   *
   * @return the lower-case name, such as {@code retry}
   */
  public String auditName() {
    return name().toLowerCase(Locale.ROOT);
  }
}
