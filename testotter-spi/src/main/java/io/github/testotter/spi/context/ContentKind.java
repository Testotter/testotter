package io.github.testotter.spi.context;

/** Kind of content passed to {@link ContextPolicy#transform} (LLD §10.2). */
public enum ContentKind {
  /** Text read from a source file. */
  SOURCE_FILE,
  /** Clause text from a spec. */
  SPEC,
  /** Rendered steering. */
  STEERING,
  /** Any other prompt text. */
  PROMPT
}
