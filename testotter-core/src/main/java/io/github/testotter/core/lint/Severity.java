package io.github.testotter.core.lint;

/** Severity of a lint finding; errors fail {@code testotter lint}. */
public enum Severity {
  /** Fails lint. */
  ERROR,
  /** Reported only. */
  WARN
}
