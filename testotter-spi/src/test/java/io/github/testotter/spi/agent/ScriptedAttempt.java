package io.github.testotter.spi.agent;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;

/** An attempt that throws the given failures in turn, then answers {@code ok}. */
final class ScriptedAttempt implements TransportRetry.Attempt<String> {

  private final Deque<Exception> failures;
  private final boolean forever;
  private final Consumer<Duration> onRun;
  private final List<Duration> remainingTimes = new ArrayList<>();

  private ScriptedAttempt(
      final List<Exception> failures, final boolean forever, final Consumer<Duration> onRun) {
    this.failures = new ArrayDeque<>(failures);
    this.forever = forever;
    this.onRun = onRun;
  }

  /** Fails with each failure once, then answers. */
  static ScriptedAttempt failing(final Exception... failures) {
    return new ScriptedAttempt(List.of(failures), false, remaining -> {});
  }

  /** Always fails with the same failure. */
  static ScriptedAttempt alwaysFailing(final Exception failure) {
    return new ScriptedAttempt(List.of(failure), true, remaining -> {});
  }

  /** Always fails with the same failure after running {@code onRun}. */
  static ScriptedAttempt alwaysFailing(final Exception failure, final Consumer<Duration> onRun) {
    return new ScriptedAttempt(List.of(failure), true, onRun);
  }

  /** The remaining time given to each run, in order. */
  List<Duration> remainingTimes() {
    return List.copyOf(remainingTimes);
  }

  @Override
  public String run(final Duration remaining) throws IOException, AgentException {
    remainingTimes.add(remaining);
    onRun.accept(remaining);
    if (failures.isEmpty()) {
      return "ok";
    }
    final Exception failure = forever ? failures.getFirst() : failures.removeFirst();
    switch (failure) {
      case IOException e -> throw e;
      case AgentException e -> throw e;
      case RuntimeException e -> throw e;
      default -> throw new IllegalArgumentException("unsupported failure " + failure);
    }
  }
}
