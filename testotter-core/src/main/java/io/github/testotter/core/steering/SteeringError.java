package io.github.testotter.core.steering;

import java.util.Objects;

/**
 * A problem in a steering file.
 *
 * @param origin the file or resource
 * @param line the 1-based line of the file
 * @param message what is wrong
 */
public record SteeringError(String origin, int line, String message) {

  /** Validates the components. */
  public SteeringError {
    Objects.requireNonNull(origin, "origin");
    Objects.requireNonNull(message, "message");
  }

  /** Returns {@code origin:line: message}. */
  @Override
  public String toString() {
    return origin + ":" + line + ": " + message;
  }
}
