package io.github.testotter.model;

/**
 * Keyword of a clause step (LLD §5.3). {@link #AND} and {@link #BUT} inherit the role of the
 * preceding keyword for coverage purposes.
 */
public enum StepKind {
  /** A {@code Given} step: precondition. */
  GIVEN,
  /** A {@code When} step: action. */
  WHEN,
  /** A {@code Then} step: expected outcome. */
  THEN,
  /** An {@code And} step: continues the preceding keyword. */
  AND,
  /** A {@code But} step: continues the preceding keyword. */
  BUT,
  /** A non-empty line inside a clause that starts with no step keyword. */
  PROSE
}
