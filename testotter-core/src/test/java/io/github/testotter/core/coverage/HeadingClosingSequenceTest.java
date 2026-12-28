package io.github.testotter.core.coverage;

import static io.github.testotter.core.AllStrings.strings;
import static org.assertj.core.api.Assertions.assertThat;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;

/** The closing-sequence removal equals the lazy pattern it replaces, and is linear. */
class HeadingClosingSequenceTest {

  /** The pattern used before: correct, but quadratic on long lines (Sonar S8786). */
  private static final Pattern LAZY =
      Pattern.compile("^(.*?)\\s*#*\\s*$"); // NOSONAR S8786: test oracle

  @Test
  void equalsTheLazyPatternOnEveryShortString() {
    for (final String text : strings("# a\t", 8)) {
      final Matcher lazy = LAZY.matcher(text);
      assertThat(lazy.matches()).as(text).isTrue();
      assertThat(MarkdownLines.withoutClosingSequence(text)).as(text).isEqualTo(lazy.group(1));
    }
  }

  @Test
  void aLongLineIsHandledQuickly() {
    final String text = "a" + " #".repeat(200_000) + "x";
    assertThat(MarkdownLines.withoutClosingSequence(text)).isEqualTo(text);
    assertThat(MarkdownLines.withoutClosingSequence("Title ## ")).isEqualTo("Title");
  }
}
