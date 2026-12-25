package io.github.testotter.spi.lang;

import java.util.Objects;

/**
 * Prompt template of a language adapter (LLD §9.1, §10.3, O5). The text of a released ID never
 * changes.
 *
 * @param id the template ID, such as {@code junit-unit@1}
 * @param text the markdown template rendered by {@code testotter-generate}
 */
public record PromptTemplate(String id, String text) {
  /** Rejects missing components and copies the collections. */
  public PromptTemplate {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(text, "text");
  }
}
