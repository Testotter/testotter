package io.github.testotter.spi;

import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Range of {@code testotter-spi} versions in interval notation (LLD §24): {@code [1.0,2.0)}, {@code
 * [1.0,1.4]}, {@code (0.9,1.0]} or {@code [1.0,)} for no upper bound. Versions are dot-separated
 * numbers; missing segments count as zero.
 *
 * @param lower the lower bound
 * @param lowerInclusive whether the lower bound is included
 * @param upper the upper bound, empty for none
 * @param upperInclusive whether the upper bound is included
 */
public record SpiVersionRange(
    String lower, boolean lowerInclusive, Optional<String> upper, boolean upperInclusive) {

  private static final String VERSION = "\\d++(?:\\.\\d++)*+";
  private static final Pattern RANGE =
      Pattern.compile("^([\\[(])\\s*+(" + VERSION + ")\\s*+,\\s*+(" + VERSION + ")?\\s*+([\\])])$");

  /** Rejects missing components and an upper bound below the lower bound. */
  public SpiVersionRange {
    Objects.requireNonNull(lower, "lower");
    Objects.requireNonNull(upper, "upper");
    if (upper.isPresent() && compare(upper.get(), lower) < 0) {
      throw new IllegalArgumentException("upper bound " + upper.get() + " is below " + lower);
    }
  }

  /**
   * Parses a range.
   *
   * @param text the range text, for example {@code [1.0,2.0)}
   * @return the range
   * @throws IllegalArgumentException if the text is not a valid range
   */
  public static SpiVersionRange parse(final String text) {
    final Matcher m = RANGE.matcher(text.trim());
    if (!m.matches()) {
      throw new IllegalArgumentException(
          "invalid SPI version range '" + text + "': expected e.g. [1.0,2.0)");
    }
    return new SpiVersionRange(
        m.group(2),
        "[".equals(m.group(1)),
        Optional.ofNullable(m.group(3)),
        "]".equals(m.group(4)));
  }

  /**
   * Tells whether a version lies in this range.
   *
   * @param version a dot-separated version such as {@code 1.2} or {@code 1.2.3}
   * @return {@code true} if the version is in the range
   */
  public boolean contains(final String version) {
    final int low = compare(version, lower);
    if (low < 0 || (low == 0 && !lowerInclusive)) {
      return false;
    }
    return upper
        .map(u -> compare(version, u))
        .map(c -> c < 0 || (c == 0 && upperInclusive))
        .orElse(true);
  }

  private static int compare(final String a, final String b) {
    final int[] x = segments(a);
    final int[] y = segments(b);
    for (int i = 0; i < Math.max(x.length, y.length); i++) {
      final int c = Integer.compare(i < x.length ? x[i] : 0, i < y.length ? y[i] : 0);
      if (c != 0) {
        return c;
      }
    }
    return 0;
  }

  private static int[] segments(final String version) {
    if (!version.matches(VERSION)) {
      throw new IllegalArgumentException("invalid version '" + version + "'");
    }
    return Arrays.stream(version.split("\\.")).mapToInt(Integer::parseInt).toArray();
  }
}
