package io.github.testotter.model;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Stable clause identifier such as {@code REFUND-003} (LLD O2): an upper-case prefix of 2 to 16
 * letters or digits starting with a letter, a hyphen and 3 to 5 digits.
 *
 * @param value the identifier text
 */
public record ClauseId(String value) {

  private static final Pattern FORMAT = Pattern.compile("^[A-Z][A-Z0-9]{1,15}-\\d{3,5}$");

  /** Validates the identifier format. */
  public ClauseId {
    Objects.requireNonNull(value, "value");
    if (!isValid(value)) {
      throw new IllegalArgumentException(
          "invalid clause ID '" + value + "': expected PREFIX-NNN, e.g. REFUND-003");
    }
  }

  /**
   * Tells whether a text is a valid clause identifier.
   *
   * @param text the text to check
   * @return {@code true} if {@code text} matches the clause ID format
   */
  public static boolean isValid(final String text) {
    return FORMAT.matcher(text).matches();
  }

  /** Returns the identifier text, so IDs read naturally in messages and reports. */
  @Override
  public String toString() {
    return value;
  }
}
