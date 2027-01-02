package io.github.testotter.core.steering;

import io.github.testotter.model.TestotterException;
import java.util.List;
import java.util.stream.Collectors;

/** A steering file cannot be parsed ({@code TOE-201}, LLD §7.1, §17). */
public final class InvalidSteeringException extends TestotterException {

  /** The error code. */
  public static final String INVALID_STEERING = "TOE-201";

  private static final long serialVersionUID = 1L;

  /** The problems, in line order. */
  private final transient List<SteeringError> errors;

  /**
   * Creates the exception.
   *
   * @param errors the problems, in line order, at least one
   */
  public InvalidSteeringException(final List<SteeringError> errors) {
    this(errors, null);
  }

  /**
   * Creates the exception with a cause.
   *
   * @param errors the problems, in line order, at least one
   * @param cause the underlying parser exception, or {@code null}
   */
  public InvalidSteeringException(final List<SteeringError> errors, final Throwable cause) {
    super(
        INVALID_STEERING,
        message(errors),
        "fix the steering file; the format is described in LLD §7.1",
        cause);
    this.errors = List.copyOf(errors);
  }

  private static String message(final List<SteeringError> errors) {
    if (errors.isEmpty()) {
      throw new IllegalArgumentException("errors must not be empty");
    }
    return "invalid steering file:\n"
        + errors.stream().map(SteeringError::toString).collect(Collectors.joining("\n"));
  }

  /**
   * Returns the problems.
   *
   * @return the problems, in line order
   */
  public List<SteeringError> errors() {
    return errors;
  }
}
