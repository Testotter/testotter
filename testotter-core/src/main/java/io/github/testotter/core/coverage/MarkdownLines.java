package io.github.testotter.core.coverage;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.commonmark.parser.Parser;
import org.commonmark.renderer.html.HtmlRenderer;

/**
 * Renders a Markdown spec line by line for the HTML report (LLD §11.5): each line keeps its own
 * row, so the gutter can show its hit. Block syntax is recognised per line (front matter, fenced
 * code, headings, list items, tables, quotes); the text of headings, list items and paragraphs is
 * rendered inline by commonmark with raw HTML escaped.
 */
final class MarkdownLines {

  private static final Pattern HEADING = Pattern.compile("^ {0,3}+(#{1,6}+)\\s++(.*)$");
  private static final Pattern ITEM = Pattern.compile("^\\s*+(?:[-*+]|\\d++[.)])\\s++(.*)$");
  private static final Pattern FENCE = Pattern.compile("^ {0,3}(```|~~~).*$");
  private static final Parser PARSER = Parser.builder().build();
  private static final HtmlRenderer RENDERER =
      HtmlRenderer.builder().escapeHtml(true).sanitizeUrls(true).build();

  private MarkdownLines() {}

  /** One rendered line: a CSS class and its HTML. */
  record Rendered(String css, String html) {}

  /**
   * Splits a source into lines ({@code \n}, {@code \r\n} or {@code \r}) and renders each.
   *
   * @param source the spec source
   * @return one entry per line; a final line break adds no empty line
   */
  static List<Rendered> render(final String source) {
    final String[] lines = source.split("\r\n|\r|\n", -1);
    final int count =
        source.isEmpty() || lines[lines.length - 1].isEmpty() ? lines.length - 1 : lines.length;
    final List<Rendered> rendered = new ArrayList<>(count);
    boolean frontMatter = count > 0 && "---".equals(lines[0].strip());
    boolean code = false;
    for (int i = 0; i < count; i++) {
      final String line = lines[i];
      if (frontMatter) {
        rendered.add(new Rendered("meta", XmlText.escape(line)));
        frontMatter = i == 0 || !"---".equals(line.strip());
      } else if (code || FENCE.matcher(line).matches()) {
        rendered.add(new Rendered("code", XmlText.escape(line)));
        code = FENCE.matcher(line).matches() != code;
      } else {
        rendered.add(text(line));
      }
    }
    return rendered;
  }

  private static Rendered text(final String line) {
    final String stripped = line.strip();
    if (stripped.isEmpty()) {
      return new Rendered("blank", "");
    }
    if (stripped.startsWith("|")) {
      return new Rendered("table", XmlText.escape(line));
    }
    if (stripped.startsWith(">")) {
      return new Rendered("quote", inline(stripped.substring(1).strip()));
    }
    final Matcher heading = HEADING.matcher(line);
    if (heading.matches()) {
      return new Rendered(
          "h" + heading.group(1).length(), inline(withoutClosingSequence(heading.group(2))));
    }
    final Matcher item = ITEM.matcher(line);
    if (item.matches()) {
      return new Rendered("item", inline(item.group(1)));
    }
    return new Rendered("text", inline(stripped));
  }

  /**
   * Removes the closing sequence of an ATX heading: trailing white space, then trailing {@code #},
   * then white space again. Done in code, not with a lazy pattern, because a pattern such as {@code
   * (.*?)\s*#*\s*$} backtracks in quadratic time on long lines.
   */
  static String withoutClosingSequence(final String text) {
    int end = trailing(text, text.length(), false);
    end = trailing(text, end, true);
    return text.substring(0, trailing(text, end, false));
  }

  /**
   * The index before the run of {@code #} (or of {@code \s} white space) that ends at {@code end}.
   */
  private static int trailing(final String text, final int end, final boolean hashes) {
    int index = end;
    while (index > 0
        && (hashes ? text.charAt(index - 1) == '#' : isSpace(text.charAt(index - 1)))) {
      index--;
    }
    return index;
  }

  /** The characters of the regular expression class {@code \s}. */
  private static boolean isSpace(final char c) {
    return c == ' ' || c == '\t' || c == '\n' || c == '\u000B' || c == '\f' || c == '\r';
  }

  /**
   * Renders one line of inline Markdown; text that commonmark reads as another block stays escaped.
   * A single line renders to at most one paragraph, {@code <p>…</p>\n}.
   */
  static String inline(final String text) {
    final String html = RENDERER.render(PARSER.parse(text));
    if (html.startsWith("<p>")) {
      return html.substring("<p>".length(), html.length() - "</p>\n".length());
    }
    return XmlText.escape(text);
  }
}
