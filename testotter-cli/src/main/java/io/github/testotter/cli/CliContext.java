package io.github.testotter.cli;

import java.io.PrintWriter;
import java.time.Clock;
import java.util.Objects;

/**
 * What every command writes to and reads the time from.
 *
 * @param out standard output
 * @param err standard error
 * @param clock the engine clock
 */
record CliContext(PrintWriter out, PrintWriter err, Clock clock) {

  /** Rejects missing components. */
  CliContext {
    Objects.requireNonNull(out, "out");
    Objects.requireNonNull(err, "err");
    Objects.requireNonNull(clock, "clock");
  }
}
