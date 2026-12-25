package io.github.testotter.spi.lang;

import java.nio.file.Path;
import java.util.Objects;

/**
 * Planned location of the managed test class of a spec (LLD §9.1).
 *
 * @param path the target file under managed sources
 * @param className the fully qualified test class name
 */
public record GeneratedFilePlan(Path path, String className) {
  /** Rejects missing components and copies the collections. */
  public GeneratedFilePlan {
    Objects.requireNonNull(path, "path");
    Objects.requireNonNull(className, "className");
  }
}
