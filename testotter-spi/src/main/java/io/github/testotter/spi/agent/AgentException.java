package io.github.testotter.spi.agent;

/** An agent call failed after transport retries (LLD §14.1, §17). */
public class AgentException extends Exception {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param message what failed
   * @param cause the underlying failure, may be {@code null}
   */
  public AgentException(final String message, final Throwable cause) {
    super(message, cause);
  }
}
