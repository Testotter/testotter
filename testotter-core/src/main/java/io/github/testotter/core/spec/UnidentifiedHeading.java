package io.github.testotter.core.spec;

import java.util.Objects;

/**
 * A level-2 heading outside fenced code that does not start with a clause ID (lint {@code TOL001}).
 *
 * @param line 1-based line of the heading
 * @param text the heading text without the {@code ##} marker
 */
public record UnidentifiedHeading(int line, String text) {

  /** Rejects missing text. */
  public UnidentifiedHeading {
    Objects.requireNonNull(text, "text");
  }
}
