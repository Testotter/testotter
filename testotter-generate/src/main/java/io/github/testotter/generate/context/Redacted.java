package io.github.testotter.generate.context;

import java.util.Objects;

/**
 * Text after the {@code transform} chain (LLD §23.3).
 *
 * @param text the transformed text
 * @param redactions how many policies changed it
 */
public record Redacted(String text, int redactions) {
  /** Rejects missing text and a negative count. */
  public Redacted {
    Objects.requireNonNull(text, "text");
    if (redactions < 0) {
      throw new IllegalArgumentException("redactions must not be negative");
    }
  }
}
