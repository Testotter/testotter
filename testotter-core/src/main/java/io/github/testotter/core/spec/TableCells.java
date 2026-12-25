package io.github.testotter.core.spec;

import io.github.testotter.model.ExampleTable;
import java.util.ArrayList;
import java.util.List;
import org.commonmark.ext.gfm.tables.TableBlock;
import org.commonmark.ext.gfm.tables.TableHead;
import org.commonmark.node.AbstractVisitor;
import org.commonmark.node.Code;
import org.commonmark.node.Node;
import org.commonmark.node.Text;

/** Reads the header and rows of a GFM table into an {@link ExampleTable}. */
final class TableCells {

  private TableCells() {}

  static ExampleTable read(final TableBlock table) {
    List<String> header = List.of();
    final List<List<String>> rows = new ArrayList<>();
    for (Node section = table.getFirstChild(); section != null; section = section.getNext()) {
      for (Node row = section.getFirstChild(); row != null; row = row.getNext()) {
        if (section instanceof TableHead) {
          header = cells(row);
        } else {
          rows.add(cells(row));
        }
      }
    }
    return new ExampleTable(header, rows, BlockMap.firstLine(table));
  }

  private static List<String> cells(final Node row) {
    final List<String> cells = new ArrayList<>();
    for (Node cell = row.getFirstChild(); cell != null; cell = cell.getNext()) {
      final CellText text = new CellText();
      cell.accept(text);
      cells.add(text.toString());
    }
    return cells;
  }

  /** Collects the literal text of a cell; inline markup such as emphasis is dropped. */
  private static final class CellText extends AbstractVisitor {

    private final List<String> parts = new ArrayList<>();

    @Override
    public void visit(final Text node) {
      parts.add(node.getLiteral());
    }

    @Override
    public void visit(final Code node) {
      parts.add(node.getLiteral());
    }

    @Override
    public String toString() {
      return String.join("", parts).strip();
    }
  }
}
