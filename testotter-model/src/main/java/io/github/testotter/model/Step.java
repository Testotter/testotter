package io.github.testotter.model;

import java.util.Objects;

/**
 * One step of a clause. A step is referred to by its 0-based index in {@link Clause#steps()}, never
 * by its line (LLD §4).
 *
 * @param kind the step keyword
 * @param text the step text, without the keyword
 * @param line the 1-based source line
 */
public record Step(StepKind kind, String text, int line) {

  /** Rejects missing components and invalid lines. */
  public Step {
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(text, "text");
    if (line < 1) {
      throw new IllegalArgumentException("line must be at least 1: " + line);
    }
  }
}
