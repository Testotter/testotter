package io.github.testotter.core.spec;

import java.util.Objects;

/**
 * A malformed, unknown or repeated {@code <!-- testotter:… -->} marker in a clause.
 *
 * @param line 1-based line of the marker
 * @param marker the marker name, e.g. {@code pending}
 * @param message human-readable description
 */
public record MarkerError(int line, String marker, String message) {

  /** Rejects missing components. */
  public MarkerError {
    Objects.requireNonNull(marker, "marker");
    Objects.requireNonNull(message, "message");
  }
}
