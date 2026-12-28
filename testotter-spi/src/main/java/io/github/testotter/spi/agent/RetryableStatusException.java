package io.github.testotter.spi.agent;

import java.io.IOException;

/**
 * A provider answered with an HTTP status that {@link TransportRetry} retries: 429 or 5xx (LLD
 * §14.1). Adapters throw it from a {@link TransportRetry.Attempt}; its message must not contain
 * credentials.
 */
public class RetryableStatusException extends IOException {

  private static final long serialVersionUID = 1L;

  /** The HTTP status. */
  private final int status;

  /**
   * Creates the exception.
   *
   * @param status the HTTP status, 429 or 500 to 599
   * @param message what failed, without credentials
   * @throws IllegalArgumentException if the status is not retryable
   */
  public RetryableStatusException(final int status, final String message) {
    super(message);
    if (!TransportRetry.isRetryable(status)) {
      throw new IllegalArgumentException("HTTP status " + status + " is not retryable");
    }
    this.status = status;
  }

  /**
   * Returns the HTTP status.
   *
   * @return 429 or 500 to 599
   */
  public int status() {
    return status;
  }
}
