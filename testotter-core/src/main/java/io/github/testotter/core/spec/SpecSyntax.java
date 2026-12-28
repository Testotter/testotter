package io.github.testotter.core.spec;

import java.util.regex.Pattern;

/** Line-level patterns of the spec format (LLD §5.3), shared by the parser, hashing and lint. */
public final class SpecSyntax {

  /** A {@code <!-- testotter:<name> <argument> -->} marker; group 1 is the name, 2 the argument. */
  public static final Pattern MARKER =
      Pattern.compile(
          "<!--\\s*+testotter:([A-Za-z-]+)((?:[^\\-\\n\\r\\u0085\\u2028\\u2029]|-(?!->))*+)-->");

  /** A leading list marker ({@code -}, {@code *}, {@code +}, {@code 1.} or {@code 1)}). */
  public static final Pattern LIST_MARKER = Pattern.compile("^\\s*(?:[-*+]|\\d{1,9}[.)])\\s+");

  /**
   * A step keyword as the first word of a line without list marker ({@code Given-like} is not one);
   * group 1 is the keyword, group 2 the rest.
   */
  public static final Pattern STEP =
      Pattern.compile("^(given|when|then|and|but)(?![\\w-])\\s*+(.*)$", Pattern.CASE_INSENSITIVE);

  private SpecSyntax() {}
}
