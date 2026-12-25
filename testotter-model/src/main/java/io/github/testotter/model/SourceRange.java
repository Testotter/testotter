package io.github.testotter.model;

/**
 * Inclusive range of 1-based source lines.
 *
 * @param startLine first line, at least 1
 * @param endLine last line, not before {@code startLine}
 */
public record SourceRange(int startLine, int endLine) {

  /** Validates the range. */
  public SourceRange {
    if (startLine < 1) {
      throw new IllegalArgumentException("startLine must be at least 1: " + startLine);
    }
    if (endLine < startLine) {
      throw new IllegalArgumentException(
          "endLine " + endLine + " is before startLine " + startLine);
    }
  }
}
