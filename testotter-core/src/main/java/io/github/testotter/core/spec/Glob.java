package io.github.testotter.core.spec;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * A repo-relative path glob: {@code *} and {@code ?} stay within one directory, a {@code **}
 * segment matches zero or more directories ({@code specs/**}{@code /*.md} matches {@code
 * specs/a.md}).
 *
 * @param base the literal directory prefix to walk, empty for the root
 * @param pattern the compiled pattern for repo-relative paths with {@code /} separators
 */
public record Glob(String base, Pattern pattern) {

  private static final String ANY_DIRECTORIES = "**";
  private static final Pattern WILDCARD = Pattern.compile("[*?]");

  /**
   * Compiles a glob.
   *
   * @param glob a relative path pattern with {@code /} separators
   * @return the compiled glob
   * @throws IllegalArgumentException if the glob is empty, absolute, or has {@code .}, {@code ..}
   *     or {@code \\} in a segment
   */
  public static Glob compile(final String glob) {
    final String[] segments = glob.split("/", -1);
    for (final String segment : segments) {
      if (segment.isEmpty()
          || "..".equals(segment)
          || ".".equals(segment)
          || segment.contains("\\")) {
        throw new IllegalArgumentException(
            "invalid glob '" + glob + "': use a relative path with / separators");
      }
    }
    final List<String> base = new ArrayList<>();
    final StringBuilder regex = new StringBuilder();
    boolean literal = true;
    for (int i = 0; i < segments.length; i++) {
      final String segment = segments[i];
      final boolean last = i == segments.length - 1;
      literal = literal && !last && !WILDCARD.matcher(segment).find();
      if (literal) {
        base.add(segment);
      }
      regex.append(segmentRegex(segment, last));
    }
    return new Glob(String.join("/", base), Pattern.compile(regex.toString()));
  }

  /**
   * Tells whether a repo-relative path matches.
   *
   * @param repoPath a path with {@code /} separators
   * @return {@code true} if the whole path matches
   */
  public boolean matches(final String repoPath) {
    return pattern.matcher(repoPath).matches();
  }

  private static String segmentRegex(final String segment, final boolean last) {
    if (ANY_DIRECTORIES.equals(segment)) {
      return last ? ".*" : "(?:[^/]+/)*";
    }
    final StringBuilder regex = new StringBuilder();
    for (int i = 0; i < segment.length(); i++) {
      final char c = segment.charAt(i);
      switch (c) {
        case '*' -> regex.append("[^/]*");
        case '?' -> regex.append("[^/]");
        default -> regex.append(Pattern.quote(String.valueOf(c)));
      }
    }
    return last ? regex.toString() : regex.append('/').toString();
  }
}
