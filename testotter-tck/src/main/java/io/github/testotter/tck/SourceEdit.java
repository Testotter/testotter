package io.github.testotter.tck;

import java.util.Objects;

/**
 * A text edit of one file of a {@link LanguageAdapterContract} fixture project: the only occurrence
 * of {@code target} is replaced by {@code replacement}.
 *
 * @param file the file, relative to the project directory, with {@code /} separators
 * @param target the text to replace; it must occur exactly once
 * @param replacement the new text
 * @param testId the test whose {@code testHash} the edit changes, or empty if it changes none
 */
public record SourceEdit(String file, String target, String replacement, String testId) {
  /** Rejects missing components and an empty target. */
  public SourceEdit {
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(target, "target");
    Objects.requireNonNull(replacement, "replacement");
    Objects.requireNonNull(testId, "testId");
    if (target.isEmpty()) {
      throw new IllegalArgumentException("target must not be empty");
    }
  }

  /**
   * Creates an edit that changes no {@code testHash}: a formatting or a fixture edit.
   *
   * @param file the file, relative to the project directory
   * @param target the text to replace
   * @param replacement the new text
   * @return the edit
   */
  public static SourceEdit of(final String file, final String target, final String replacement) {
    return new SourceEdit(file, target, replacement, "");
  }
}
