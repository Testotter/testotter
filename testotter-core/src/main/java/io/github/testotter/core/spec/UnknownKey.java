package io.github.testotter.core.spec;

import java.util.Objects;

/**
 * A front matter key that the spec format does not define; reported by lint as {@code TOL010}.
 *
 * @param key the key; nested keys are dotted, e.g. {@code pending.owner}
 * @param line 1-based line of the key in the spec file
 */
public record UnknownKey(String key, int line) {

  /** Rejects a missing key. */
  public UnknownKey {
    Objects.requireNonNull(key, "key");
  }
}
