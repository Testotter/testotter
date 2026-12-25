package io.github.testotter.core.spec;

/** The Markdown block a source line belongs to; a higher priority wins for nested blocks. */
enum LineKind {
  BLANK(0),
  /** Not blank, but in no block that commonmark reports (thematic breaks, link definitions). */
  OTHER(1),
  TEXT(1),
  HEADING(2),
  HTML(3),
  QUOTE(4),
  TABLE(5),
  CODE(6);

  private final int priority;

  LineKind(final int priority) {
    this.priority = priority;
  }

  boolean outranks(final LineKind other) {
    return priority > other.priority;
  }
}
