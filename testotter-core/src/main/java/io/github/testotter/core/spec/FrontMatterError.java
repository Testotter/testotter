package io.github.testotter.core.spec;

import java.util.Objects;

/**
 * An error in a spec's front matter.
 *
 * @param kind what is wrong
 * @param key the affected key (dotted for nested keys), or empty when no key applies
 * @param line 1-based line in the spec file
 * @param message human-readable description
 */
public record FrontMatterError(Kind kind, String key, int line, String message) {

  /** Rejects missing components. */
  public FrontMatterError {
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(key, "key");
    Objects.requireNonNull(message, "message");
  }

  /** Kinds of front matter errors. */
  public enum Kind {
    /** The opening {@code ---} has no closing {@code ---}. */
    UNTERMINATED,
    /** The YAML cannot be parsed (this includes keys that are not plain strings). */
    MALFORMED_YAML,
    /** A key occurs twice in the same mapping. */
    DUPLICATE_KEY,
    /** A required key is absent or has no value. */
    MISSING_KEY,
    /** A value has the wrong YAML type, e.g. a list where a string is expected. */
    WRONG_TYPE,
    /** A value has the right type but is not allowed, e.g. an unknown level. */
    INVALID_VALUE
  }
}
