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
 * @param types the fully qualified names of the types that the canonical text refers to, sorted and
 *     without duplicates, other than the types of the JDK and the test libraries and the types the
 *     text declares; generated tests may use them (G010, LLD §10.4)
 */
public record SubjectModel(
    String canonicalText, String hash, List<Path> files, List<String> types) {
  /** Rejects missing components and copies the collections. */
  public SubjectModel {
    Objects.requireNonNull(canonicalText, "canonicalText");
    Objects.requireNonNull(hash, "hash");
    files = List.copyOf(files);
    types = List.copyOf(types);
  }
}
