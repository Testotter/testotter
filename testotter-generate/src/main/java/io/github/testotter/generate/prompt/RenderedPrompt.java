package io.github.testotter.generate.prompt;

import java.util.Objects;

/**
 * A rendered prompt, after the context policies (LLD §10.3).
 *
 * @param templateId the template ID, {@code <name>@<n>}
 * @param systemPrompt the part above the {@code <!-- testotter:user -->} marker
 * @param userPrompt the part below the marker, with the feedback of the previous attempt
 * @param redactions how many policy transforms changed the clause text or the prompt
 */
public record RenderedPrompt(
    String templateId, String systemPrompt, String userPrompt, int redactions) {
  /** Rejects missing components. */
  public RenderedPrompt {
    Objects.requireNonNull(templateId, "templateId");
    Objects.requireNonNull(systemPrompt, "systemPrompt");
    Objects.requireNonNull(userPrompt, "userPrompt");
  }

  /**
   * The size of the prompt, for the budget estimate (LLD §10.8).
   *
   * @return the number of characters of both parts
   */
  public long chars() {
    return (long) systemPrompt.length() + userPrompt.length();
  }
}
