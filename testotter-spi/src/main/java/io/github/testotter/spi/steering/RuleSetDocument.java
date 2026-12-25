package io.github.testotter.spi.steering;

import java.util.Objects;

/**
 * One steering rule-set document as loaded (LLD §7.1, §23.5).
 *
 * @param origin where it came from (file path or JAR entry), used in error messages
 * @param content markdown with front matter
 */
public record RuleSetDocument(String origin, String content) {
  /** Rejects missing components and copies the collections. */
  public RuleSetDocument {
    Objects.requireNonNull(origin, "origin");
    Objects.requireNonNull(content, "content");
  }
}
