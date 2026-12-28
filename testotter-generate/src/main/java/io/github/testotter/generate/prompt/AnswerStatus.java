package io.github.testotter.generate.prompt;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

/** The {@code status} of an agent answer (LLD §10.3). */
public enum AnswerStatus {
  /** Every target clause is implemented. */
  OK,
  /** The agent needs answers to its questions. */
  AMBIGUOUS,
  /** The API cannot express a clause. */
  CANNOT_IMPLEMENT;

  /**
   * The status as written in the JSON.
   *
   * @return {@code ok}, {@code ambiguous} or {@code cannot_implement}
   */
  public String wireName() {
    return name().toLowerCase(Locale.ROOT);
  }

  /**
   * Reads a status from the JSON.
   *
   * @param text the {@code status} value
   * @return the status, or empty if the text names none
   */
  public static Optional<AnswerStatus> of(final String text) {
    return Arrays.stream(values()).filter(status -> status.wireName().equals(text)).findFirst();
  }
}
