package io.github.testotter.spi.lang;

import java.util.Objects;

/**
 * Canonical index of the support code: fixtures, builders, drivers, probes (LLD §8, §10.2).
 *
 * @param canonicalText signatures and documentation as canonical text
 * @param hash the {@code supportHash}, formatted {@code sha256:<hex>}
 */
public record SupportIndex(String canonicalText, String hash) {
  /** Rejects missing components and copies the collections. */
  public SupportIndex {
    Objects.requireNonNull(canonicalText, "canonicalText");
    Objects.requireNonNull(hash, "hash");
  }
}
