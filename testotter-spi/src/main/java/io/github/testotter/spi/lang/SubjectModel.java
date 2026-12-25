package io.github.testotter.spi.lang;

import java.util.Objects;

/**
 * Canonical description of a spec's subject, or of its driver and probes (LLD §8, §9.4).
 *
 * @param canonicalText signatures, annotations and documentation as canonical text
 * @param hash the {@code subjectHash}, formatted {@code sha256:<hex>}
 */
public record SubjectModel(String canonicalText, String hash) {
  /** Rejects missing components and copies the collections. */
  public SubjectModel {
    Objects.requireNonNull(canonicalText, "canonicalText");
    Objects.requireNonNull(hash, "hash");
  }
}
