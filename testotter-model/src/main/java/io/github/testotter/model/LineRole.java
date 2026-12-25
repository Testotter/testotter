package io.github.testotter.model;

/** Role of a source line inside a clause, used for per-line coverage (LLD §4, §11.4). */
public enum LineRole {
  /** The clause heading ({@code ## ID Title}). */
  HEADING,
  /** A {@code Given} step. */
  GIVEN,
  /** A {@code When} step. */
  WHEN,
  /** A {@code Then} step. */
  THEN,
  /** An {@code And} or {@code But} step. */
  AND,
  /** A data row of the example table. */
  TABLE_ROW,
  /** An implementation note ({@code > impl:}). */
  NOTE,
  /** Any other non-empty line. */
  PROSE
}
