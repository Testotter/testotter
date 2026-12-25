package io.github.testotter.core.spec;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Parses the clauses of a spec file (LLD §5.3).
 *
 * <p>A clause starts at a level-2 heading {@code ## <ID> <title>} and ends before the next level-1
 * or level-2 heading or EOF. Headings inside fenced code are not headings. Line numbers are 1-based
 * lines of the file, front matter included.
 */
public final class SpecParser {

  private static final Pattern LINE_BREAK = Pattern.compile("\\R");
  private static final Pattern CLAUSE_HEADING =
      Pattern.compile("^(?<id>[A-Z][A-Z0-9]{1,15}-\\d{3,5})\\s+(?<title>.+)$");
  private static final Pattern ATX_OPEN = Pattern.compile("^\\s{0,3}#{1,6}(?:\\s+|$)");
  private static final Pattern ATX_CLOSE = Pattern.compile("\\s+#+\\s*$");
  private static final int CLAUSE_LEVEL = 2;

  private SpecParser() {}

  /**
   * Parses a discovered spec file.
   *
   * @param file the spec file
   * @return the clauses and the problems found, with the front matter of the file
   */
  public static ParsedSpec parse(final SpecFile file) {
    final List<String> lines = new ArrayList<>(Arrays.asList(LINE_BREAK.split(file.text(), -1)));
    final int frontMatterLines = Math.min(file.frontMatter().bodyLine() - 1, lines.size());
    for (int i = 0; i < frontMatterLines; i++) {
      lines.set(i, "");
    }
    final BlockMap blocks = BlockMap.of(lines);
    final List<BlockMap.HeadingLine> boundaries =
        blocks.headings().stream().filter(heading -> heading.level() <= CLAUSE_LEVEL).toList();
    final List<Clause> clauses = new ArrayList<>();
    final List<UnidentifiedHeading> unidentified = new ArrayList<>();
    final List<MarkerError> markerErrors = new ArrayList<>();
    for (int i = 0; i < boundaries.size(); i++) {
      final BlockMap.HeadingLine heading = boundaries.get(i);
      if (heading.level() != CLAUSE_LEVEL) {
        continue;
      }
      final String text = headingText(lines.get(heading.line() - 1));
      final Matcher match = CLAUSE_HEADING.matcher(text);
      if (!match.matches()) {
        unidentified.add(new UnidentifiedHeading(heading.line(), text));
        continue;
      }
      final int lastLine =
          i + 1 < boundaries.size() ? boundaries.get(i + 1).line() - 1 : lines.size();
      clauses.add(
          new ClauseReader(lines, blocks, markerErrors)
              .read(
                  new ClauseId(match.group("id")),
                  match.group("title").strip(),
                  heading.line(),
                  lastLine));
    }
    return new ParsedSpec(file.path(), file.frontMatter(), clauses, unidentified, markerErrors);
  }

  /** Returns the text of an ATX or setext heading line without its {@code #} markers. */
  private static String headingText(final String line) {
    final String open = ATX_OPEN.matcher(line).replaceFirst("");
    return ATX_CLOSE.matcher(open).replaceFirst("").strip();
  }
}
