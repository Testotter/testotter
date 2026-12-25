package io.github.testotter.model;

import java.util.List;

/**
 * Example table of a data-driven clause (LLD §5.3): each row becomes one invocation of a
 * parameterized test.
 *
 * @param header the parameter names
 * @param rows the data rows, cell values as written
 * @param firstLine the 1-based source line of the header row
 */
public record ExampleTable(List<String> header, List<List<String>> rows, int firstLine) {

  /** Copies the header and every row, and validates the line. */
  public ExampleTable {
    header = List.copyOf(header);
    rows = rows.stream().<List<String>>map(List::copyOf).toList();
    if (firstLine < 1) {
      throw new IllegalArgumentException("firstLine must be at least 1: " + firstLine);
    }
  }
}
