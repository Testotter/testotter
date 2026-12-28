package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.junit.jupiter.api.Test;

class LogCaptureTest {

  @Test
  void capturesMessagesAndFailuresAtEveryLevelWhileOpen() {
    final Logger logger = Logger.getLogger("testotter.tck.capture");
    final Level before = Logger.getLogger("").getLevel();
    final IOException boom = new IOException("boom");
    try (LogCapture capture = new LogCapture()) {
      logger.log(Level.FINEST, () -> "detail one");
      logger.log(Level.WARNING, boom, () -> "failed");
      capture.flush();

      assertThat(capture.logged())
          .containsExactly("detail one", "failed\njava.io.IOException: boom");
    }
    logger.info("after close");

    assertThat(Logger.getLogger("").getLevel()).isEqualTo(before);
  }

  @Test
  void describesCausesAndSuppressedFailuresOnce() {
    final IllegalStateException cause = new IllegalStateException("cause");
    final RuntimeException failure = new RuntimeException("top", cause);
    final IOException suppressed = new IOException("suppressed");
    failure.addSuppressed(suppressed);
    suppressed.initCause(cause);

    assertThat(LogCapture.describe(failure))
        .isEqualTo(
            "\njava.lang.RuntimeException: top"
                + "\njava.lang.IllegalStateException: cause"
                + "\njava.io.IOException: suppressed");
    assertThat(LogCapture.describe(null)).isEmpty();
  }
}
