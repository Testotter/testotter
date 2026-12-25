package io.github.testotter.core.spec;

import java.util.List;
import java.util.Objects;

/** The outcome of parsing the front matter of a spec file. */
public sealed interface FrontMatterResult {

  /**
   * Returns the line where the Markdown body starts.
   *
   * @return 1-based line after the closing {@code ---}; one past the last line if there is none
   */
  int bodyLine();

  /**
   * Valid front matter.
   *
   * @param frontMatter the typed values
   * @param bodyLine 1-based line after the closing {@code ---}
   */
  record Parsed(FrontMatter frontMatter, int bodyLine) implements FrontMatterResult {

    /** Rejects missing front matter. */
    public Parsed {
      Objects.requireNonNull(frontMatter, "frontMatter");
    }
  }

  /**
   * Front matter with at least one error.
   *
   * @param errors the errors, ordered by line
   * @param bodyLine 1-based line after the closing {@code ---}
   */
  record Invalid(List<FrontMatterError> errors, int bodyLine) implements FrontMatterResult {

    /** Copies the errors and requires at least one. */
    public Invalid {
      errors = List.copyOf(errors);
      if (errors.isEmpty()) {
        throw new IllegalArgumentException("an invalid result needs at least one error");
      }
    }
  }
}
