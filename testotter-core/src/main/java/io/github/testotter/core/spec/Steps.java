package io.github.testotter.core.spec;

import io.github.testotter.model.Step;
import io.github.testotter.model.StepKind;
import java.util.ArrayList;
import java.util.List;

/** Step helpers shared by lint, coverage and generation. */
public final class Steps {

  private Steps() {}

  /**
   * Returns the effective kind of every step (LLD §4): {@code AND} and {@code BUT} take the kind of
   * the nearest preceding {@code GIVEN}, {@code WHEN} or {@code THEN}; prose steps do not count. An
   * {@code AND} or {@code BUT} with no such step before it keeps its own kind.
   *
   * @param steps the steps of one clause, in order
   * @return the effective kinds, one per step
   */
  public static List<StepKind> effectiveKinds(final List<Step> steps) {
    final List<StepKind> kinds = new ArrayList<>(steps.size());
    StepKind current = null;
    for (final Step step : steps) {
      final StepKind kind = step.kind();
      if (kind == StepKind.GIVEN || kind == StepKind.WHEN || kind == StepKind.THEN) {
        current = kind;
      }
      final boolean continuation = kind == StepKind.AND || kind == StepKind.BUT;
      kinds.add(continuation && current != null ? current : kind);
    }
    return List.copyOf(kinds);
  }
}
