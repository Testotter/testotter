package io.github.testotter.generate.orchestrate;

import java.time.Duration;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.LongSupplier;

/** Adds up the time a unit spends per phase (LLD §19), from a nanosecond ticker. */
final class PhaseClock {

  /** The phases of a unit. */
  enum Phase {
    CONTEXT,
    AGENT,
    COMPILE,
    RUN
  }

  private final LongSupplier ticker;
  private final Map<Phase, Long> nanos = new EnumMap<>(Phase.class);

  PhaseClock(final LongSupplier ticker) {
    this.ticker = ticker;
  }

  /** The current tick, to pass to {@link #stop}. */
  long start() {
    return ticker.getAsLong();
  }

  /** Adds the time since {@code start} to a phase. */
  void stop(final Phase phase, final long start) {
    nanos.merge(phase, ticker.getAsLong() - start, Long::sum);
  }

  Timings timings() {
    return new Timings(
        duration(Phase.CONTEXT),
        duration(Phase.AGENT),
        duration(Phase.COMPILE),
        duration(Phase.RUN));
  }

  private Duration duration(final Phase phase) {
    return Duration.ofNanos(nanos.getOrDefault(phase, 0L));
  }
}
