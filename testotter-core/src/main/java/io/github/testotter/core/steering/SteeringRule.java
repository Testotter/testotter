package io.github.testotter.core.steering;

import java.util.Objects;
import java.util.Optional;

/**
 * A named rule of a rule set (LLD §7.1). Later layers can remove it with {@code overrides}.
 *
 * @param id the rule ID, e.g. {@code assertj.no-hamcrest}
 * @param lint the deterministic counterpart, if any
 */
public record SteeringRule(String id, Optional<LintCheck> lint) {

  /** Validates the components. */
  public SteeringRule {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(lint, "lint");
  }
}
