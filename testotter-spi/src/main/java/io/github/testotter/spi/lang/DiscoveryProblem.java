package io.github.testotter.spi.lang;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A problem in the Testotter annotations of test code, such as {@code @TestotterExempt} with an
 * empty reason (lint {@code TOL020}, LLD §6, §9.2).
 *
 * @param code the lint rule code, such as {@code TOL020}
 * @param file the source file
 * @param line the 1-based line of the annotation
 * @param message the description
 */
public record DiscoveryProblem(String code, Path file, int line, String message) {
  /** Rejects missing components and a line before 1. */
  public DiscoveryProblem {
    Objects.requireNonNull(code, "code");
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(message, "message");
    if (line < 1) {
      throw new IllegalArgumentException("line must be at least 1: " + line);
    }
  }
}
