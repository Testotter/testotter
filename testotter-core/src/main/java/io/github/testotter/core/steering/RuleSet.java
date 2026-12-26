package io.github.testotter.core.steering;

import io.github.testotter.model.Level;
import java.util.List;
import java.util.Objects;

/**
 * One steering file (LLD §7.1).
 *
 * @param id the rule-set ID, e.g. {@code assertj}
 * @param title a human-readable title; the ID when the file has none
 * @param appliesTo the levels the set applies to, in {@link Level} order, never empty
 * @param overrides rule IDs from earlier layers this set removes
 * @param optional {@code true} if the set applies only to specs naming it in {@code steering:}
 * @param rules the named rules, in file order
 * @param body the markdown guidance, with {@code \n} line breaks and no surrounding blank lines
 * @param origin where the set was loaded from (resource or file path), for messages
 */
public record RuleSet(
    String id,
    String title,
    List<Level> appliesTo,
    List<String> overrides,
    boolean optional,
    List<SteeringRule> rules,
    String body,
    String origin) {

  /** Validates and copies the components. */
  public RuleSet {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(title, "title");
    appliesTo = List.copyOf(appliesTo);
    if (appliesTo.isEmpty()) {
      throw new IllegalArgumentException("appliesTo must not be empty");
    }
    overrides = List.copyOf(overrides);
    rules = List.copyOf(rules);
    Objects.requireNonNull(body, "body");
    Objects.requireNonNull(origin, "origin");
  }

  /**
   * Tells whether the set applies to a level.
   *
   * @param level the clause's level
   * @return {@code true} if {@link #appliesTo()} contains it
   */
  public boolean appliesTo(final Level level) {
    return appliesTo.contains(level);
  }
}
