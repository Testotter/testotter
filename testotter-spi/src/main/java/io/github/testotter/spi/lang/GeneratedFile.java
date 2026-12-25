package io.github.testotter.spi.lang;

import java.nio.file.Path;
import java.util.Objects;

/**
 * A generated source file (LLD §9.1).
 *
 * @param path the file under managed sources
 * @param source the complete source text
 */
public record GeneratedFile(Path path, String source) {
  /** Rejects missing components and copies the collections. */
  public GeneratedFile {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(source, "source");
  }
}
