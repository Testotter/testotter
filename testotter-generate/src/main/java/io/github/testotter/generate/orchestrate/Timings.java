package io.github.testotter.generate.orchestrate;

import java.time.Duration;
import java.util.Objects;

/**
 * The time a unit spent in each phase (LLD §19).
 *
 * @param context building the context
 * @param agent agent calls
 * @param compile compiling
 * @param run running the tests
 */
public record Timings(Duration context, Duration agent, Duration compile, Duration run) {

  /** No time spent. */
  public static final Timings ZERO =
      new Timings(Duration.ZERO, Duration.ZERO, Duration.ZERO, Duration.ZERO);

  /** Rejects missing components. */
  public Timings {
    Objects.requireNonNull(context, "context");
    Objects.requireNonNull(agent, "agent");
    Objects.requireNonNull(compile, "compile");
    Objects.requireNonNull(run, "run");
  }
}
