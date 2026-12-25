package io.github.testotter.spi.guardrail;

import java.util.List;
import java.util.Objects;

/**
 * Read-only view of the effective steering of a clause (LLD §7.2, §23.4).
 *
 * @param renderedMarkdown the rendered steering markdown
 * @param hash the {@code steeringHash}
 * @param lints the lint counterparts of all rules
 */
public record EffectiveSteeringView(
    String renderedMarkdown, String hash, List<SteeringLint> lints) {
  /** Rejects missing components and copies the collections. */
  public EffectiveSteeringView {
    Objects.requireNonNull(renderedMarkdown, "renderedMarkdown");
    Objects.requireNonNull(hash, "hash");
    lints = List.copyOf(lints);
  }
}
