package io.github.testotter.cli;

import java.io.PrintWriter;
import java.nio.file.Path;
import java.time.Clock;
import java.util.Objects;

/**
 * What every command writes to, reads the time from and resolves relative paths against.
 *
 * @param out standard output
 * @param err standard error
 * @param clock the engine clock
 * @param workingDir the directory relative path options are resolved against
 */
record CliContext(PrintWriter out, PrintWriter err, Clock clock, Path workingDir) {

  /** Rejects missing components. */
  CliContext {
    Objects.requireNonNull(out, "out");
    Objects.requireNonNull(err, "err");
    Objects.requireNonNull(clock, "clock");
    Objects.requireNonNull(workingDir, "workingDir");
  }
}
