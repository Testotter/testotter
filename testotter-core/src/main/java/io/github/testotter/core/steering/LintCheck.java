package io.github.testotter.core.steering;

import java.util.Objects;

/**
 * Deterministic counterpart of a steering rule, enforced by the guardrails (LLD §7.1, §10.4).
 * {@link #check()} and {@link #argument()} are the {@code SteeringLint} values of the SPI.
 */
public sealed interface LintCheck {

  /**
   * Returns the check name as written in the steering file.
   *
   * @return e.g. {@code forbidImport}
   */
  String check();

  /**
   * Returns the argument as text.
   *
   * @return the pattern, or the number of seconds
   */
  String argument();

  /**
   * Forbids imports matching a pattern.
   *
   * @param pattern a fully qualified name; a trailing {@code *} matches any suffix
   */
  record ForbidImport(String pattern) implements LintCheck {
    /** Validates the pattern. */
    public ForbidImport {
      Patterns.require(pattern);
    }

    @Override
    public String check() {
      return "forbidImport";
    }

    @Override
    public String argument() {
      return pattern;
    }
  }

  /**
   * Forbids calls of methods matching a pattern.
   *
   * @param pattern {@code fully.qualified.Type.method}; a trailing {@code *} matches any suffix
   */
  record ForbidCall(String pattern) implements LintCheck {
    /** Validates the pattern. */
    public ForbidCall {
      Patterns.require(pattern);
    }

    @Override
    public String check() {
      return "forbidCall";
    }

    @Override
    public String argument() {
      return pattern;
    }
  }

  /**
   * Forbids annotations matching a pattern.
   *
   * @param pattern a fully qualified annotation name; a trailing {@code *} matches any suffix
   */
  record ForbidAnnotation(String pattern) implements LintCheck {
    /** Validates the pattern. */
    public ForbidAnnotation {
      Patterns.require(pattern);
    }

    @Override
    public String check() {
      return "forbidAnnotation";
    }

    @Override
    public String argument() {
      return pattern;
    }
  }

  /**
   * Requires an import matching a pattern in every generated test class.
   *
   * @param pattern a fully qualified name; a trailing {@code *} matches any suffix
   */
  record RequireImport(String pattern) implements LintCheck {
    /** Validates the pattern. */
    public RequireImport {
      Patterns.require(pattern);
    }

    @Override
    public String check() {
      return "requireImport";
    }

    @Override
    public String argument() {
      return pattern;
    }
  }

  /**
   * Limits timeouts in tests (for example Awaitility's {@code atMost}).
   *
   * @param seconds the maximum, at least 1
   */
  record MaxTimeoutSeconds(int seconds) implements LintCheck {
    /** Validates the limit. */
    public MaxTimeoutSeconds {
      if (seconds < 1) {
        throw new IllegalArgumentException("maxTimeoutSeconds must be at least 1: " + seconds);
      }
    }

    @Override
    public String check() {
      return "maxTimeoutSeconds";
    }

    @Override
    public String argument() {
      return Integer.toString(seconds);
    }
  }

  /** Validation shared by the pattern checks. */
  final class Patterns {
    private Patterns() {}

    static void require(final String pattern) {
      Objects.requireNonNull(pattern, "pattern");
      if (pattern.isBlank()) {
        throw new IllegalArgumentException("lint pattern must not be blank");
      }
    }
  }
}
