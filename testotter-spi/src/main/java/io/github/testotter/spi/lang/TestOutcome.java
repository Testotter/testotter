package io.github.testotter.spi.lang;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;

/**
 * Result of one test run in process (LLD §9.5).
 *
 * @param testId the test ID
 * @param status the outcome
 * @param duration the run time
 * @param failureMessage the failure message, if the test failed
 * @param stackTrace the stack trace, truncated to 40 lines, if the test failed
 */
public record TestOutcome(
    String testId,
    TestStatus status,
    Duration duration,
    Optional<String> failureMessage,
    Optional<String> stackTrace) {
  /** Rejects missing components and copies the collections. */
  public TestOutcome {
    Objects.requireNonNull(testId, "testId");
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(duration, "duration");
    Objects.requireNonNull(failureMessage, "failureMessage");
    Objects.requireNonNull(stackTrace, "stackTrace");
  }
}
