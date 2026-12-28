package io.github.testotter.tck.trivial.io;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Reads files for a guardrail rule, outside the rule's package, so only the run time check sees it.
 */
public final class Disk {

  private Disk() {}

  /**
   * Reads a file.
   *
   * @param file the file
   * @return its content
   */
  public static String read(final Path file) {
    try {
      return Files.readString(file);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
