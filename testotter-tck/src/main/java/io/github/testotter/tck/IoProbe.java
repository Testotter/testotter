package io.github.testotter.tck;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import jdk.jfr.consumer.RecordingStream;

/**
 * Records the file and socket I/O of an action on the current thread with JDK Flight Recorder
 * events, without a security manager or an agent (LLD §29).
 */
final class IoProbe {

  /** The JFR I/O events, recorded at every duration. */
  private static final List<String> EVENTS =
      List.of("jdk.FileRead", "jdk.FileWrite", "jdk.SocketRead", "jdk.SocketWrite");

  private IoProbe() {}

  /**
   * Runs an action and returns its I/O on the current thread.
   *
   * @param action the action
   * @return the events, as JFR prints them
   */
  // JFR events name the thread they happened on; only the current thread runs the checks.
  @SuppressWarnings("PMD.DoNotUseThreads")
  static List<String> record(final Runnable action) {
    final long thread = Thread.currentThread().threadId();
    final List<String> accesses = Collections.synchronizedList(new ArrayList<>());
    try (RecordingStream stream = new RecordingStream()) {
      EVENTS.forEach(event -> stream.enable(event).withThreshold(Duration.ZERO));
      stream.onEvent(event ->
          Optional.ofNullable(event.getThread())
              .filter(origin -> origin.getJavaThreadId() == thread)
              .ifPresent(origin -> accesses.add(event.toString())));
      stream.startAsync();
      action.run();
      stream.stop();
    }
    return List.copyOf(accesses);
  }
}
