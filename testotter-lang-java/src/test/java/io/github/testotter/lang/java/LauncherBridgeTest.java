package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import org.junit.jupiter.api.Test;

/** Stack traces of failed tests (LLD §9.5): causes included, 40 lines, {@code \n} breaks. */
class LauncherBridgeTest {

  @Test
  void aTraceListsCausesAndStopsAtACycle() {
    final IllegalStateException outer = new IllegalStateException("outer\r\nsecond line");
    final IOException inner = new IOException("inner");
    outer.setStackTrace(new StackTraceElement[] {new StackTraceElement("a.B", "m", "B.java", 3)});
    inner.setStackTrace(new StackTraceElement[] {new StackTraceElement("a.C", "n", "C.java", 7)});
    outer.initCause(inner);
    inner.initCause(outer);

    assertThat(LauncherBridge.trace(outer))
        .isEqualTo(
            """
            java.lang.IllegalStateException: outer
            second line
            \tat a.B.m(B.java:3)
            Caused by: java.io.IOException: inner
            \tat a.C.n(C.java:7)\
            """);
  }

  @Test
  void aTraceKeepsTheFirstFortyLines() {
    final IllegalStateException error = new IllegalStateException("deep");
    final StackTraceElement[] frames = new StackTraceElement[100];
    for (int i = 0; i < frames.length; i++) {
      frames[i] = new StackTraceElement("a.B", "m" + i, "B.java", i + 1);
    }
    error.setStackTrace(frames);
    error.initCause(new IOException("never shown"));

    final String trace = LauncherBridge.trace(error);

    assertThat(trace.split("\n", -1)).hasSize(LauncherBridge.TRACE_LINES);
    assertThat(trace).endsWith("\tat a.B.m38(B.java:39)").doesNotContain("never shown");
  }
}
