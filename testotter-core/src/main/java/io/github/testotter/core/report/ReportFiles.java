package io.github.testotter.core.report;

import io.github.testotter.spi.report.ReportKind;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** File access of the built-in sinks. */
final class ReportFiles {

  private ReportFiles() {}

  /** Writes UTF-8 text, creating parent directories. */
  static void write(final Path file, final String text) {
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(file, text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write " + file, e);
    }
  }

  /** Reads UTF-8 text. */
  static String read(final Path file) {
    try {
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read " + file, e);
    }
  }

  /** Rejects a kind that a coverage-only sink does not accept. */
  static void requireCoverage(final String sink, final ReportKind kind) {
    if (kind != ReportKind.COVERAGE) {
      throw new IllegalArgumentException(sink + " accepts only COVERAGE, not " + kind);
    }
  }

  /** A path as text with {@code /} separators. */
  static String slashes(final Path path) {
    return path.toString().replace('\\', '/');
  }
}
