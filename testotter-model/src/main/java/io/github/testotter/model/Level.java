package io.github.testotter.model;

/** Test level of a spec (front matter {@code level}, LLD §5.2). */
public enum Level {
  /** Unit level: the spec names a {@code subject} class. */
  UNIT,
  /** Integration level: the spec names a {@code driver} and optional probes. */
  INTEGRATION
}
