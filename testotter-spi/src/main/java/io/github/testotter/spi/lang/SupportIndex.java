package io.github.testotter.spi.lang;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Canonical index of the support code: fixtures, builders, drivers, probes (LLD §8, §10.2).
 *
 * @param canonicalText signatures and documentation as canonical text
 * @param hash the {@code supportHash}, formatted {@code sha256:<hex>}
 * @param files the source files that contribute to the index, relative to the project directory, in
 *     reading order without duplicates; the context builder admits each through the context
 *     policies (LLD §10.2)
 * @param types the fully qualified names of the types that the canonical text refers to, sorted and
 *     without duplicates, other than the types of the JDK and the test libraries and the types the
 *     text declares; generated tests may use them (G010, LLD §10.4)
 */
public record SupportIndex(
    String canonicalText, String hash, List<Path> files, List<String> types) {
  /** Rejects missing components and copies the collections. */
  public SupportIndex {
    Objects.requireNonNull(canonicalText, "canonicalText");
    Objects.requireNonNull(hash, "hash");
    files = List.copyOf(files);
    types = List.copyOf(types);
  }
}
