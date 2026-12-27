package io.github.testotter.spi.agent;

import java.io.IOException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Retries the transport of one agent call (LLD §14.1): an {@link IOException}, including a {@link
 * RetryableStatusException} for HTTP 429 and 5xx, is retried three times with a backoff of 1 s, 4 s
 * and 16 s. The request timeout is the deadline of the whole call, retries and backoff included: no
 * attempt starts after it, and a backoff that would end after it is not started. These retries are
 * counted separately from the validation attempts of generation (§10.5).
 */
// Backoff waits on the calling thread by design; Testotter runs on a plain JVM, not in a container.
@SuppressWarnings("PMD.DoNotUseThreads")
public final class TransportRetry {

  /** The backoff before the first, second and third retry. */
  public static final List<Duration> BACKOFF =
      List.of(Duration.ofSeconds(1), Duration.ofSeconds(4), Duration.ofSeconds(16));

  private final Sleeper sleeper;
  private final Clock clock;

  /** Creates a helper that sleeps with {@link Thread#sleep(Duration)} on the system clock. */
  public TransportRetry() {
    this(Thread::sleep, Clock.systemUTC());
  }

  /**
   * Creates a helper with an injected sleeper and clock, for tests.
   *
   * @param sleeper waits for a backoff
   * @param clock the clock that measures the deadline
   */
  public TransportRetry(final Sleeper sleeper, final Clock clock) {
    this.sleeper = Objects.requireNonNull(sleeper, "sleeper");
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  /**
   * Tells whether an HTTP status is retried.
   *
   * @param status an HTTP status
   * @return {@code true} for 429 and 500 to 599
   */
  public static boolean isRetryable(final int status) {
    return status == 429 || (status >= 500 && status <= 599);
  }

  /**
   * Runs an attempt, retrying transport failures until it succeeds, the retries are used up or the
   * deadline has passed.
   *
   * @param timeout the deadline of the whole call, measured from now
   * @param attempt one try of the call
   * @param <T> the result type
   * @return the result of the first successful attempt
   * @throws AgentException if the last attempt failed, the deadline passed, the thread was
   *     interrupted, or an attempt threw an {@code AgentException} (never retried)
   */
  public <T> T call(final Duration timeout, final Attempt<T> attempt) throws AgentException {
    Objects.requireNonNull(timeout, "timeout");
    Objects.requireNonNull(attempt, "attempt");
    final Instant deadline = clock.instant().plus(timeout);
    IOException last = null;
    for (int retry = 0; ; retry++) {
      final Duration remaining = Duration.between(clock.instant(), deadline);
      if (!remaining.isPositive()) {
        throw timedOut(timeout, last);
      }
      try {
        return attempt.run(remaining);
      } catch (final IOException e) {
        last = e;
      }
      if (retry == BACKOFF.size()) {
        throw new AgentException(
            "agent call failed after " + (retry + 1) + " attempts: " + last.getMessage(), last);
      }
      final Duration backoff = BACKOFF.get(retry);
      if (!clock.instant().plus(backoff).isBefore(deadline)) {
        throw timedOut(timeout, last);
      }
      sleep(backoff, last);
    }
  }

  private void sleep(final Duration backoff, final IOException last) throws AgentException {
    try {
      sleeper.sleep(backoff);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      final AgentException interrupted = new AgentException("agent call interrupted", e);
      interrupted.addSuppressed(last);
      throw interrupted;
    }
  }

  private static AgentException timedOut(final Duration timeout, final IOException last) {
    final String reason = last == null ? "" : ": " + last.getMessage();
    return new AgentException("agent call timed out after " + timeout + reason, last);
  }

  /**
   * One try of an agent call.
   *
   * @param <T> the result type
   */
  @FunctionalInterface
  public interface Attempt<T> {

    /**
     * Runs the try.
     *
     * @param remaining the time left until the deadline; the try should not wait longer
     * @return the result
     * @throws IOException a transport failure, retried
     * @throws AgentException a failure that is not retried
     */
    T run(Duration remaining) throws IOException, AgentException;
  }

  /** Waits for a backoff. */
  @FunctionalInterface
  public interface Sleeper {

    /**
     * Waits.
     *
     * @param duration how long
     * @throws InterruptedException if the thread is interrupted
     */
    void sleep(Duration duration) throws InterruptedException;
  }
}
