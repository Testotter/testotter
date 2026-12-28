package io.github.testotter.generate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.testotter.generate.context.Redacted;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Generation value types reject invalid components. */
class ValuesTest {

  @Test
  void budgetRejectsNegativeCostAndNonPositiveLimits() {
    assertThat(new Budget(BigDecimal.ZERO, 1, 1).maxClauses()).isEqualTo(1);
    assertThatIllegalArgumentException().isThrownBy(() -> new Budget(new BigDecimal("-1"), 1, 1));
    assertThatIllegalArgumentException().isThrownBy(() -> new Budget(BigDecimal.ONE, 0, 1));
    assertThatIllegalArgumentException().isThrownBy(() -> new Budget(BigDecimal.ONE, 1, 0));
  }

  @Test
  void redactedRejectsANegativeCount() {
    assertThatIllegalArgumentException().isThrownBy(() -> new Redacted("x", -1));
  }
}
