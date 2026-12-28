package io.github.testotter.spi.agent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class TransportRetryTest {

  private static final Duration MINUTE = Duration.ofMinutes(1);

  private final FakeClock clock = new FakeClock();
  private final List<Duration> sleeps = new ArrayList<>();
  private final TransportRetry retry =
      new TransportRetry(
          duration -> {
            sleeps.add(duration);
            clock.advance(duration);
          },
          clock);

  @Test
  void aSuccessfulFirstAttemptDoesNotSleep() throws AgentException {
    final String result = retry.call(MINUTE, ScriptedAttempt.failing());

    assertThat(result).isEqualTo("ok");
    assertThat(sleeps).isEmpty();
  }

  @Test
  void transportFailuresAreRetriedWithBackoffAndTheRemainingTime() throws AgentException {
    final ScriptedAttempt attempt =
        ScriptedAttempt.failing(
            new RetryableStatusException(503, "overloaded"), new IOException("reset"));

    final String result = retry.call(MINUTE, attempt);

    assertThat(result).isEqualTo("ok");
    assertThat(sleeps).containsExactly(Duration.ofSeconds(1), Duration.ofSeconds(4));
    assertThat(attempt.remainingTimes())
        .containsExactly(MINUTE, Duration.ofSeconds(59), Duration.ofSeconds(55));
  }

  @Test
  void afterThreeRetriesTheLastFailureIsReported() {
    final IOException last = new IOException("connection reset");
    final ScriptedAttempt attempt = ScriptedAttempt.alwaysFailing(last);

    assertThatThrownBy(() -> retry.call(MINUTE, attempt))
        .isInstanceOf(AgentException.class)
        .hasMessage("agent call failed after 4 attempts: connection reset")
        .hasCause(last);
    assertThat(attempt.remainingTimes()).hasSize(4);
    assertThat(sleeps).isEqualTo(TransportRetry.BACKOFF);
  }

  @Test
  void aBackoffEndingAfterTheDeadlineIsNotStarted() {
    final ScriptedAttempt attempt =
        ScriptedAttempt.alwaysFailing(new RetryableStatusException(429, "rate limited"));

    assertThatThrownBy(() -> retry.call(Duration.ofSeconds(3), attempt))
        .isInstanceOf(AgentException.class)
        .hasMessage("agent call timed out after PT3S: rate limited")
        .hasCauseInstanceOf(RetryableStatusException.class);
    assertThat(attempt.remainingTimes()).hasSize(2);
    assertThat(sleeps).containsExactly(Duration.ofSeconds(1));
  }

  @Test
  void noAttemptStartsAfterTheDeadline() {
    final ScriptedAttempt attempt = ScriptedAttempt.failing();

    assertThatThrownBy(() -> retry.call(Duration.ZERO, attempt))
        .isInstanceOf(AgentException.class)
        .hasMessage("agent call timed out after PT0S")
        .hasNoCause();
    assertThat(attempt.remainingTimes()).isEmpty();
  }

  @Test
  void anAttemptThatUsesUpTheTimeEndsTheCall() {
    final ScriptedAttempt attempt =
        ScriptedAttempt.alwaysFailing(new IOException("read timed out"), clock::advance);

    assertThatThrownBy(() -> retry.call(Duration.ofSeconds(2), attempt))
        .isInstanceOf(AgentException.class)
        .hasMessage("agent call timed out after PT2S: read timed out");
    assertThat(sleeps).isEmpty();
  }

  @Test
  void agentExceptionsAndRuntimeExceptionsAreNotRetried() {
    final AgentException refused = new AgentException("refused", null);
    final IllegalStateException bug = new IllegalStateException("bug");

    assertThatThrownBy(() -> retry.call(MINUTE, ScriptedAttempt.failing(refused)))
        .isSameAs(refused);
    assertThatThrownBy(() -> retry.call(MINUTE, ScriptedAttempt.failing(bug))).isSameAs(bug);
    assertThat(sleeps).isEmpty();
  }

  @Test
  void theDefaultHelperRunsTheAttempt() throws AgentException {
    final String result = new TransportRetry().call(MINUTE, ScriptedAttempt.failing());

    assertThat(result).isEqualTo("ok");
  }
}
