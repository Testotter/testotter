package io.github.testotter.agent.claudecode;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Stops a CLI process and every process it started, on every platform (LLD §14.1). */
final class Processes {

  /** How long a process may take to exit after it was asked to. */
  static final Duration GRACE = Duration.ofSeconds(2);

  private Processes() {}

  /**
   * Stops a process: lists its descendants, asks it to exit ({@code SIGTERM}; on Windows {@code
   * destroy} already terminates it), waits up to {@link #GRACE}, then terminates it and every
   * descendant forcibly. Descendants are listed first because they leave the tree once the parent
   * is gone. Keeps the thread's interrupt flag.
   *
   * @param process the process
   */
  static void stop(final Process process) {
    final List<ProcessHandle> tree = new ArrayList<>(process.descendants().toList());
    process.destroy();
    if (!await(process)) {
      tree.addAll(process.descendants().toList());
      process.destroyForcibly();
    }
    tree.forEach(ProcessHandle::destroyForcibly);
    await(process);
  }

  // Keeps the interrupt flag when the wait is interrupted.
  @SuppressWarnings("PMD.DoNotUseThreads")
  private static boolean await(final Process process) {
    try {
      return process.waitFor(GRACE.toMillis(), TimeUnit.MILLISECONDS);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      return false;
    }
  }
}
