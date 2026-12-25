package io.github.testotter.spi.context;

import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * Where content passed to {@link ContextPolicy#transform} comes from (LLD §23.3).
 *
 * @param kind the content kind
 * @param file the source file, if the content was read from one
 */
public record ContentOrigin(ContentKind kind, Optional<Path> file) {
  /** Rejects missing components and copies the collections. */
  public ContentOrigin {
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(file, "file");
  }
}
