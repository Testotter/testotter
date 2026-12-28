package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link IoProbe} records the file I/O of the current thread only. */
class IoProbeTest {

  @Test
  void recordsReadsOfTheCurrentThread(@TempDir final Path dir) throws IOException {
    final Path file = Files.writeString(dir.resolve("read.txt"), "x", StandardCharsets.UTF_8);

    assertThat(IoProbe.record(() -> read(file)))
        .isNotEmpty()
        .allSatisfy(event -> assertThat(event).contains("jdk.FileRead", "read.txt"));
  }

  // A second thread is the case under test.
  @SuppressWarnings("PMD.DoNotUseThreads")
  @Test
  void ignoresOtherThreads(@TempDir final Path dir) throws IOException {
    final Path file = Files.writeString(dir.resolve("other.txt"), "x", StandardCharsets.UTF_8);
    final Thread other = new Thread(() -> read(file));

    assertThat(IoProbe.record(() -> startAndJoin(other))).isEmpty();
  }

  @SuppressWarnings("PMD.DoNotUseThreads")
  private static void startAndJoin(final Thread thread) {
    thread.start();
    try {
      thread.join();
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  private static void read(final Path file) {
    try {
      Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
