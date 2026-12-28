package io.github.testotter.lang.java.guardrail;

import java.util.regex.Pattern;

/**
 * Steering lint patterns (LLD §7.1): a pattern matches a resolved fully qualified name; {@code *}
 * matches any characters, dots included; every other character must match exactly.
 */
final class Globs {

  private Globs() {}

  /** Compiles a pattern. */
  static Pattern compile(final String glob) {
    final StringBuilder regex = new StringBuilder();
    final String[] parts = glob.split("\\*", -1);
    for (int i = 0; i < parts.length; i++) {
      if (i > 0) {
        regex.append(".*");
      }
      if (!parts[i].isEmpty()) {
        regex.append(Pattern.quote(parts[i]));
      }
    }
    return Pattern.compile(regex.toString());
  }
}
