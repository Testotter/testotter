package io.github.testotter.core.spec;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Step;
import io.github.testotter.model.StepKind;
import java.util.List;
import org.junit.jupiter.api.Test;

class StepsTest {

  private static Step step(final StepKind kind) {
    return new Step(kind, "x", 1);
  }

  @Test
  void continuationsTakeThePrecedingKeyword() {
    assertThat(
            Steps.effectiveKinds(
                List.of(
                    step(StepKind.BUT),
                    step(StepKind.GIVEN),
                    step(StepKind.AND),
                    step(StepKind.PROSE),
                    step(StepKind.BUT),
                    step(StepKind.THEN),
                    step(StepKind.AND))))
        .containsExactly(
            StepKind.BUT,
            StepKind.GIVEN,
            StepKind.GIVEN,
            StepKind.PROSE,
            StepKind.GIVEN,
            StepKind.THEN,
            StepKind.THEN);
  }

  @Test
  void noStepsGiveNoKinds() {
    assertThat(Steps.effectiveKinds(List.of())).isEmpty();
  }
}
