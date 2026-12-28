package io.github.testotter.core.spec;

import static io.github.testotter.core.AllStrings.strings;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** {@link SpecSyntax#MARKER} finds the same markers as the lazy pattern it replaces. */
class MarkerPatternTest {

  /** The pattern used before: correct, but super-linear on long lines (Sonar S8786). */
  private static final Pattern LAZY =
      Pattern.compile("<!--\\s*testotter:([A-Za-z-]+)(.*?)-->"); // NOSONAR S8786: test oracle

  @Test
  void findsTheSameMarkersAsTheLazyPattern() {
    for (final String tail : strings("a->x ", 7)) {
      for (final String text :
          List.of("<!-- testotter:" + tail, "<!--testotter:p" + tail + "-->", "x" + tail)) {
        assertThat(found(SpecSyntax.MARKER, text)).as(text).isEqualTo(found(LAZY, text));
      }
    }
  }

  @Test
  void aLongLineWithoutEndIsHandledQuickly() {
    final String text = "<!-- testotter:pending " + "- ".repeat(200_000);
    assertThat(SpecSyntax.MARKER.matcher(text).find()).isFalse();
  }

  private static List<String> found(final Pattern pattern, final String text) {
    return pattern
        .matcher(text)
        .results()
        .map(MatchResult::group)
        .map(m -> m + "|" + pattern.matcher(m).replaceFirst("$1|$2"))
        .toList();
  }
}
