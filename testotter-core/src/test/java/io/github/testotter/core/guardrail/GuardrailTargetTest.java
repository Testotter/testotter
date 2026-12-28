package io.github.testotter.core.guardrail;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import java.util.List;
import org.junit.jupiter.api.Test;

/** {@link GuardrailTarget} rejects missing components. */
class GuardrailTargetTest {

  @Test
  void rejectsMissingComponents() {
    assertThatThrownBy(
            () -> new GuardrailTarget(null, new EffectiveSteeringView("", "", List.of())))
        .isInstanceOf(NullPointerException.class);
  }
}
