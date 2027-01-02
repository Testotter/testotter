package io.github.testotter.lang.java.guardrail;

import java.util.stream.Collectors;

/**
 * Gives the constructors without a body of a canonical text (LLD §9.4) an empty body, so that the
 * text parses: {@code public Name(int a);} becomes {@code public Name(int a) {}}, and the compact
 * constructor of a record {@code public Name;} becomes {@code public Name {}}. Java allows bodiless
 * methods, but not bodiless constructors.
 *
 * <p>The canonical text prints each constructor on one line, so the text is read line by line and
 * in linear time: an optional access modifier, optional type parameters, a name that starts with an
 * upper-case letter, a parameter list and an optional {@code throws} clause, then {@code ;}.
 */
final class BodilessConstructors {

  private static final String THROWS = "throws";

  private BodilessConstructors() {}

  /**
   * Returns the text with an empty body for every bodiless constructor; lines end with {@code \n}.
   *
   * @param source the text; readers accept {@code \n}, {@code \r\n} and {@code \r}
   * @return the text with the constructors completed
   */
  static String withBodies(final String source) {
    return source
        .lines()
        .map(BodilessConstructors::line)
        .collect(Collectors.joining("\n", "", source.isEmpty() ? "" : "\n"));
  }

  private static String line(final String line) {
    final String text = line.stripTrailing();
    if (!text.endsWith(";")) {
      return line;
    }
    final String declaration = text.substring(0, text.length() - 1).stripTrailing();
    return isConstructor(declaration) ? declaration + " {}" : line;
  }

  /** Whether the text is a constructor declaration without its {@code ;}. */
  static boolean isConstructor(final String text) {
    int at = skipSpace(text, 0);
    at = afterModifier(text, at);
    at = afterTypeParameters(text, at);
    if (at < 0 || at >= text.length() || !isUpperCase(text.charAt(at))) {
      return false;
    }
    at++;
    while (at < text.length() && isWordChar(text.charAt(at))) {
      at++;
    }
    at = skipSpace(text, at);
    return at == text.length() || (text.charAt(at) == '(' && isParametersAndThrows(text, at + 1));
  }

  /** After {@code public}, {@code protected} or {@code private} and the space that follows. */
  private static int afterModifier(final String text, final int at) {
    for (final String modifier : new String[] {"public", "protected", "private"}) {
      final int end = at + modifier.length();
      if (text.startsWith(modifier, at)
          && end < text.length()
          && Character.isWhitespace(text.charAt(end))) {
        return skipSpace(text, end);
      }
    }
    return at;
  }

  /** After {@code <...>} and the space that follows; -1 if the {@code >} is missing. */
  private static int afterTypeParameters(final String text, final int at) {
    if (at >= text.length() || text.charAt(at) != '<') {
      return at;
    }
    final int close = text.indexOf('>', at);
    return close < 0 ? -1 : skipSpace(text, close + 1);
  }

  /** {@code ...)} with an optional {@code throws} clause, without {@code ;} or <code>{</code>. */
  private static boolean isParametersAndThrows(final String text, final int from) {
    final String rest = text.substring(from);
    final int close = rest.lastIndexOf(')');
    if (close < 0 || rest.indexOf(';') >= 0 || rest.indexOf('{') >= 0) {
      return false;
    }
    final String tail = rest.substring(close + 1).strip();
    return tail.isEmpty()
        || (tail.startsWith(THROWS)
            && tail.length() > THROWS.length() + 1
            && Character.isWhitespace(tail.charAt(THROWS.length())));
  }

  private static int skipSpace(final String text, final int from) {
    int at = from;
    while (at < text.length() && Character.isWhitespace(text.charAt(at))) {
      at++;
    }
    return at;
  }

  private static boolean isUpperCase(final char c) {
    return c >= 'A' && c <= 'Z';
  }

  private static boolean isWordChar(final char c) {
    return c == '_' || isUpperCase(c) || (c >= 'a' && c <= 'z') || (c >= '0' && c <= '9');
  }
}
