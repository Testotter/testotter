package io.github.testotter.core.coverage;

import java.util.ArrayList;
import java.util.List;

/** Builds indented XML text with {@code \n} line breaks. */
final class XmlText {

  private final List<String> lines = new ArrayList<>();

  /** Appends one line, indented by two spaces per level. */
  void line(final int level, final String content) {
    lines.add("  ".repeat(level) + content);
  }

  /** Escapes text and attribute values. */
  static String escape(final String value) {
    return value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;");
  }

  /** Returns the lines, each ending with {@code \n}. */
  @Override
  public String toString() {
    return String.join("\n", lines) + "\n";
  }
}
