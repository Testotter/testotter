package io.github.testotter.spi.lang;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Canonical description of a spec's subject, or of its driver and probes (LLD §8, §9.4).
 *
 * @param canonicalText signatures, annotations and documentation as canonical text
 * @param hash the {@code subjectHash}, formatted {@code sha256:<hex>}
 * @param files the source files the text was read from, relative to the project directory, in
 *     reading order without duplicates; the context builder admits each through the context
 *     policies (LLD §10.2)
 */
public record SubjectModel(String canonicalText, String hash, List<Path> files) {
  /** Rejects missing components and copies the collections. */
  public SubjectModel {
    Objects.requireNonNull(canonicalText, "canonicalText");
    Objects.requireNonNull(hash, "hash");
    files = List.copyOf(files);
  }
}
