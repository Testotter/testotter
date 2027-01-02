package io.github.testotter.model;

import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Base of every Testotter error that stops an operation (LLD §17): a stable code {@code TOE-nnn}, a
 * message and a hint on how to fix it.
 */
public class TestotterException extends RuntimeException {

  private static final long serialVersionUID = 1L;
  private static final Pattern CODE_FORMAT = Pattern.compile("TOE-\\d{3}");

  /** The error code, e.g. {@code TOE-101}. */
  private final String code;

  /** What the user can do about the error. */
  private final String hint;

  /**
   * Creates an exception.
   *
   * @param code the error code {@code TOE-nnn}
   * @param message what went wrong
   * @param hint what the user can do about it
   */
  public TestotterException(final String code, final String message, final String hint) {
    this(code, message, hint, null);
  }

  /**
   * Creates an exception with a cause.
   *
   * @param code the error code {@code TOE-nnn}
   * @param message what went wrong
   * @param hint what the user can do about it
   * @param cause the underlying exception, or {@code null}
   */
  public TestotterException(
      final String code, final String message, final String hint, final Throwable cause) {
    super(Objects.requireNonNull(message, "message"), cause);
    Objects.requireNonNull(code, "code");
    if (!CODE_FORMAT.matcher(code).matches()) {
      throw new IllegalArgumentException("invalid error code '" + code + "': expected TOE-nnn");
    }
    this.code = code;
    this.hint = Objects.requireNonNull(hint, "hint");
  }

  /**
   * Returns the error code.
   *
   * @return the code, e.g. {@code TOE-101}
   */
  public String code() {
    return code;
  }

  /**
   * Returns the hint.
   *
   * @return what the user can do about the error
   */
  public String hint() {
    return hint;
  }
}
