package io.github.testotter.tck;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Captures everything logged through {@code java.util.logging}, the default backend of {@code
 * System.Logger}, at every level while it is open (LLD §14.2, §19).
 */
final class LogCapture extends Handler implements AutoCloseable {

  private final Logger root = Logger.getLogger("");
  private final Level previousLevel;
  private final SimpleFormatter formatter = new SimpleFormatter();
  private final Queue<String> lines = new ConcurrentLinkedQueue<>();

  /** Starts capturing. */
  LogCapture() {
    super();
    previousLevel = root.getLevel();
    setLevel(Level.ALL);
    root.setLevel(Level.ALL);
    root.addHandler(this);
  }

  @Override
  public void publish(final LogRecord logRecord) {
    final String text = formatter.formatMessage(logRecord) + describe(logRecord.getThrown());
    lines.add(text);
  }

  @Override
  public void flush() {
    // Nothing is buffered.
  }

  /**
   * Returns what was logged so far.
   *
   * @return the formatted messages with their stack traces, one entry per record
   */
  List<String> logged() {
    return List.copyOf(lines);
  }

  /**
   * Describes a failure with the {@code toString()} of it, its causes and suppressed exceptions,
   * which hold every message a stack trace would show.
   *
   * @param failure the failure, may be {@code null}
   * @return the description, empty for {@code null}
   */
  static String describe(final Throwable failure) {
    final StringBuilder text = new StringBuilder();
    final Set<Throwable> seen = Collections.newSetFromMap(new IdentityHashMap<>());
    final Deque<Throwable> pending = new ArrayDeque<>();
    if (failure != null) {
      pending.add(failure);
    }
    while (!pending.isEmpty()) {
      final Throwable next = pending.remove();
      if (seen.add(next)) {
        text.append('\n').append(next);
        if (next.getCause() != null) {
          pending.add(next.getCause());
        }
        pending.addAll(Arrays.asList(next.getSuppressed()));
      }
    }
    return text.toString();
  }

  /** Stops capturing and restores the root logger level. */
  @Override
  public void close() {
    root.removeHandler(this);
    root.setLevel(previousLevel);
  }
}
