package io.github.testotter.lang.java.guardrail;

import io.github.testotter.model.Step;
import io.github.testotter.model.StepKind;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * G009: {@code assertedThenSteps} lists every {@code Then} and And-after-Then step index of the
 * clause (LLD §4, §10.3) once, and nothing else. The violations concern the response, so they have
 * no line.
 */
final class G009AssertedThenSteps extends JavaRule {

  G009AssertedThenSteps() {
    super("G009");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final Set<Integer> thenSteps = thenSteps(clause.clause().steps());
    final List<Integer> listed = clause.assertedThenSteps();
    final String id = clause.clause().id().value();
    final Set<Integer> missing = new TreeSet<>(thenSteps);
    listed.forEach(missing::remove);
    final Set<Integer> wrong = new TreeSet<>();
    final Set<Integer> seen = new HashSet<>();
    for (final Integer index : listed) {
      if (!thenSteps.contains(index) || !seen.add(index)) {
        wrong.add(index);
      }
    }
    final List<GuardrailViolation> violations = new ArrayList<>();
    if (!missing.isEmpty()) {
      violations.add(
          at(
              Optional.empty(),
              "the Then steps "
                  + missing
                  + " of "
                  + id
                  + " are not in assertedThenSteps; assert each of them and list it"));
    }
    if (!wrong.isEmpty()) {
      violations.add(
          at(
              Optional.empty(),
              "assertedThenSteps of "
                  + id
                  + " lists "
                  + wrong
                  + " more than once or as a step that is not a Then step; list each Then step"
                  + " index once"));
    }
    return violations;
  }

  /**
   * The indexes of the {@code Then} steps and of the {@code And}/{@code But} steps whose nearest
   * preceding {@code Given}, {@code When} or {@code Then} is a {@code Then}; prose steps do not
   * count (LLD §4).
   */
  private static Set<Integer> thenSteps(final List<Step> steps) {
    final Set<Integer> indexes = new TreeSet<>();
    StepKind current = null;
    for (int i = 0; i < steps.size(); i++) {
      final StepKind kind = steps.get(i).kind();
      if (kind == StepKind.GIVEN || kind == StepKind.WHEN || kind == StepKind.THEN) {
        current = kind;
      }
      final boolean continuation = kind == StepKind.AND || kind == StepKind.BUT;
      if (kind == StepKind.THEN || (continuation && current == StepKind.THEN)) {
        indexes.add(i);
      }
    }
    return indexes;
  }
}
