package io.github.testotter.spi.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;

class TransportRetryInterruptTest {

  @Test
  // The check reads and clears the interrupt flag of the test thread.
  @SuppressWarnings("PMD.DoNotUseThreads")
  void anInterruptedBackoffStopsTheCallAndKeepsTheInterrupt() {
    final IOException failure = new IOException("reset");
    final TransportRetry interrupted =
        new TransportRetry(TransportRetryInterruptTest::interrupt, new FakeClock());

    assertThatThrownBy(
            () -> interrupted.call(Duration.ofMinutes(1), ScriptedAttempt.alwaysFailing(failure)))
        .isInstanceOf(AgentException.class)
        .hasMessage("agent call interrupted")
        .hasCauseInstanceOf(InterruptedException.class)
        .satisfies(e -> assertThat(e.getSuppressed()).containsExactly(failure));
    assertThat(Thread.interrupted()).isTrue();
  }

  private static void interrupt(final Duration duration) throws InterruptedException {
    throw new InterruptedException("stop after " + duration);
  }

  @Test
  void onlyRateLimitsAndServerErrorsAreRetryable() {
    assertThat(List.of(429, 500, 503, 599)).allMatch(TransportRetry::isRetryable);
    assertThat(List.of(200, 400, 404, 499, 600)).noneMatch(TransportRetry::isRetryable);
  }

  @Test
  void aRetryableStatusExceptionKeepsItsStatusAndRejectsOtherStatuses() {
    assertThat(new RetryableStatusException(503, "overloaded").status()).isEqualTo(503);
    assertThatThrownBy(() -> new RetryableStatusException(404, "not found"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("HTTP status 404 is not retryable");
  }
}
