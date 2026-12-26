package io.github.testotter.core.lock;

import java.util.Locale;
import java.util.Objects;

/**
 * A semantic review of a locked test (Phase 2, LLD §11.1); valid only while both hashes match.
 *
 * @param verdict the reviewer's verdict
 * @param clauseHash the {@code clauseHash} that was reviewed
 * @param testHash the {@code testHash} that was reviewed
 * @param reason the reviewer's explanation
 */
public record Review(Verdict verdict, String clauseHash, String testHash, String reason) {

  /** Rejects missing components. */
  public Review {
    Objects.requireNonNull(verdict, "verdict");
    Objects.requireNonNull(clauseHash, "clauseHash");
    Objects.requireNonNull(testHash, "testHash");
    Objects.requireNonNull(reason, "reason");
  }

  /** Review verdicts, written in lower case. */
  public enum Verdict {
    /** The test matches the clause. */
    CONSISTENT,
    /** The test does not match the clause. */
    INCONSISTENT,
    /** The reviewer could not decide. */
    UNSURE;

    /**
     * Returns the name used in lock files.
     *
     * @return e.g. {@code consistent}
     */
    public String json() {
      return name().toLowerCase(Locale.ROOT);
    }
  }
}
