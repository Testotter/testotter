package io.github.testotter.cli;

import java.util.Objects;

/**
 * What a command prints and how it ends.
 *
 * @param text the text output
 * @param json the JSON output
 * @param failed whether the command exits with {@code 1}
 */
record CommandOutput(String text, String json, boolean failed) {

  /** Rejects missing output. */
  CommandOutput {
    Objects.requireNonNull(text, "text");
    Objects.requireNonNull(json, "json");
  }

  /**
   * The output in a format.
   *
   * @param format the format
   * @return the text or the JSON
   */
  String in(final Format format) {
    return format == Format.JSON ? json : text;
  }
}
