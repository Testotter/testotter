package io.github.testotter.core.spec;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TablesExtension;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.BlockQuote;
import org.commonmark.node.FencedCodeBlock;
import org.commonmark.node.Heading;
import org.commonmark.node.HtmlBlock;
import org.commonmark.node.IndentedCodeBlock;
import org.commonmark.node.Node;
import org.commonmark.node.Paragraph;
import org.commonmark.node.SourceSpan;
import org.commonmark.parser.IncludeSourceSpans;
import org.commonmark.parser.Parser;

/** Per-line block kinds, headings and tables of a Markdown body, from commonmark source spans. */
final class BlockMap {

  private static final Parser PARSER =
      Parser.builder()
          .extensions(List.of(TablesExtension.create()))
          .includeSourceSpans(IncludeSourceSpans.BLOCKS)
          .build();

  private final LineKind[] kinds;
  private final List<HeadingLine> headings = new ArrayList<>();
  private final List<TableBlock> tables = new ArrayList<>();

  /**
   * A level-1 to level-6 heading.
   *
   * @param line 1-based line of the heading text
   * @param level heading level
   */
  record HeadingLine(int line, int level) {}

  private BlockMap(final int lineCount) {
    kinds = new LineKind[lineCount];
    Arrays.fill(kinds, LineKind.BLANK);
  }

  static BlockMap of(final List<String> lines) {
    final BlockMap map = new BlockMap(lines.size());
    final Node document = PARSER.parse(String.join("\n", lines));
    document.accept(map.new Collector());
    for (int i = 0; i < lines.size(); i++) {
      if (map.kinds[i] == LineKind.BLANK && !lines.get(i).isBlank()) {
        map.kinds[i] = LineKind.OTHER;
      }
    }
    return map;
  }

  /** Returns the block kind of a 1-based line. */
  LineKind kind(final int line) {
    return kinds[line - 1];
  }

  List<HeadingLine> headings() {
    return headings;
  }

  /** Returns the first table that starts within the 1-based line range. */
  Optional<TableBlock> firstTable(final int fromLine, final int toLine) {
    return tables.stream()
        .filter(table -> {
          final int line = firstLine(table);
          return line >= fromLine && line <= toLine;
        })
        .findFirst();
  }

  /** Returns the 1-based line where a block starts. */
  static int firstLine(final Node node) {
    return node.getSourceSpans().get(0).getLineIndex() + 1;
  }

  private void mark(final Node node, final LineKind kind) {
    for (final SourceSpan span : node.getSourceSpans()) {
      final int index = span.getLineIndex();
      if (kind.outranks(kinds[index])) {
        kinds[index] = kind;
      }
    }
  }

  /** Visits the blocks; inline nodes are not needed. */
  private final class Collector extends AbstractVisitor {

    @Override
    public void visit(final Heading heading) {
      headings.add(new HeadingLine(firstLine(heading), heading.getLevel()));
      mark(heading, LineKind.HEADING);
    }

    @Override
    public void visit(final FencedCodeBlock code) {
      mark(code, LineKind.CODE);
    }

    @Override
    public void visit(final IndentedCodeBlock code) {
      mark(code, LineKind.CODE);
    }

    @Override
    public void visit(final BlockQuote quote) {
      mark(quote, LineKind.QUOTE);
      visitChildren(quote);
    }

    @Override
    public void visit(final HtmlBlock html) {
      mark(html, LineKind.HTML);
    }

    @Override
    public void visit(final Paragraph paragraph) {
      mark(paragraph, LineKind.TEXT);
    }

    @Override
    public void visit(final org.commonmark.node.CustomBlock block) {
      // The tables extension is the only one installed, so every custom block is a table.
      final TableBlock table = (TableBlock) block;
      tables.add(table);
      mark(table, LineKind.TABLE);
    }
  }
}
