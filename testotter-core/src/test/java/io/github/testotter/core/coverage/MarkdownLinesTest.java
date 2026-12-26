package io.github.testotter.core.coverage;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.coverage.MarkdownLines.Rendered;
import org.junit.jupiter.api.Test;

/** Line-by-line Markdown rendering of the HTML report (LLD §11.5). */
class MarkdownLinesTest {

  @Test
  void everyBlockKindGetsItsClass() {
    assertThat(
            MarkdownLines.render(
                """
                ---
                level: unit
                ---
                # Refunds ##

                Some *prose* with `code`.
                - Given an **order**
                2. When paid
                | a | b |
                > Note: keep it
                ```java
                # not a heading
                ```
                after
                """))
        .containsExactly(
            new Rendered("meta", "---"),
            new Rendered("meta", "level: unit"),
            new Rendered("meta", "---"),
            new Rendered("h1", "Refunds"),
            new Rendered("blank", ""),
            new Rendered("text", "Some <em>prose</em> with <code>code</code>."),
            new Rendered("item", "Given an <strong>order</strong>"),
            new Rendered("item", "When paid"),
            new Rendered("table", "| a | b |"),
            new Rendered("quote", "Note: keep it"),
            new Rendered("code", "```java"),
            new Rendered("code", "# not a heading"),
            new Rendered("code", "```"),
            new Rendered("text", "after"));
  }

  @Test
  void rawHtmlIsEscaped() {
    assertThat(MarkdownLines.inline("a <script>x</script> & b"))
        .isEqualTo("a &lt;script&gt;x&lt;/script&gt; &amp; b");
  }

  @Test
  void textThatIsAnotherBlockStaysEscaped() {
    assertThat(MarkdownLines.inline("***")).isEqualTo("***");
    assertThat(MarkdownLines.inline("<div>")).isEqualTo("&lt;div&gt;");
  }

  @Test
  void everyLineBreakIsAccepted() {
    assertThat(MarkdownLines.render("a\r\nb\rc\n"))
        .extracting(Rendered::html)
        .containsExactly("a", "b", "c");
    assertThat(MarkdownLines.render("a")).extracting(Rendered::html).containsExactly("a");
    assertThat(MarkdownLines.render("")).isEmpty();
  }

  @Test
  void aSpecWithoutFrontMatterStartsWithText() {
    assertThat(MarkdownLines.render("# A\n---\n"))
        .extracting(Rendered::css)
        .containsExactly("h1", "text");
  }
}
