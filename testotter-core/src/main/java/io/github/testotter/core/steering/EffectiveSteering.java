package io.github.testotter.core.steering;

import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.SteeringLint;
import java.util.List;
import java.util.Objects;

/**
 * The steering of one clause after resolution (LLD §7.2).
 *
 * @param sets the effective rule sets, in order; later sets take precedence
 * @param renderedMarkdown the guidance shown to the agent
 * @param hash {@code steeringHash} (LLD §8): SHA-256 over the rendered markdown and the canonical
 *     JSON of all lint rules
 */
public record EffectiveSteering(List<RuleSet> sets, String renderedMarkdown, String hash) {

  /** Validates and copies the components. */
  public EffectiveSteering {
    sets = List.copyOf(sets);
    Objects.requireNonNull(renderedMarkdown, "renderedMarkdown");
    Objects.requireNonNull(hash, "hash");
  }

  /**
   * Returns the lint counterparts of the effective rules.
   *
   * @return one entry per rule with a lint check, in set and rule order
   */
  public List<SteeringLint> lints() {
    return sets.stream()
        .flatMap(set -> set.rules().stream())
        .flatMap(rule ->
            rule.lint().stream()
                .map(lint -> new SteeringLint(rule.id(), lint.check(), lint.argument())))
        .toList();
  }

  /**
   * Returns the view the guardrail SPI receives (LLD §23.10).
   *
   * @return markdown, hash and lints
   */
  public EffectiveSteeringView view() {
    return new EffectiveSteeringView(renderedMarkdown, hash, lints());
  }
}
