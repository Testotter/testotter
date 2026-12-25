package io.github.testotter.spi.lang;

import java.nio.file.Path;
import java.util.Objects;

/**
 * One compiler diagnostic (LLD §9.5).
 *
 * @param file the source file
 * @param line the 1-based line, or 0 if unknown
 * @param message the compiler message
 */
public record CompileError(Path file, int line, String message) {
  /** Rejects missing components and copies the collections. */
  public CompileError {
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(message, "message");
  }
}
