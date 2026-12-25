package io.github.testotter.spi.guardrail;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Read-only view of a generated file (LLD §23.4).
 *
 * @param path the planned file
 * @param source the complete source text
 */
public record GeneratedFileView(Path path, String source) {
  /** Rejects missing components and copies the collections. */
  public GeneratedFileView {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(source, "source");
  }
}
