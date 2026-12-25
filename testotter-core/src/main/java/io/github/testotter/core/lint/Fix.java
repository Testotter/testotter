package io.github.testotter.core.lint;

import java.util.Objects;
import java.util.Optional;

/**
 * An automatic fix for one line of a spec file, applied by {@code lint --fix}.
 *
 * @param line 1-based line to change
 * @param replacement the new line text without line terminator, or empty to delete the line
 */
public record Fix(int line, Optional<String> replacement) {

  /** Rejects a missing replacement and lines before 1. */
  public Fix {
    Objects.requireNonNull(replacement, "replacement");
    if (line < 1) {
      throw new IllegalArgumentException("line must be at least 1: " + line);
    }
  }
}
