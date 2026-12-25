package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.policy.PolicyDecision;
import org.junit.jupiter.api.Test;

/** Allow and refuse decisions of context policies and policy enforcers. */
class DecisionsTest {

  @Test
  void allowIsASingleton() {
    assertThat(FileDecision.allow()).isSameAs(FileDecision.allow());
    assertThat(ContextDecision.allow()).isInstanceOf(ContextDecision.Allow.class);
    assertThat(PolicyDecision.allow()).isInstanceOf(PolicyDecision.Allow.class);
  }

  @Test
  void refusalsCarryTheirReason() {
    assertThat(FileDecision.deny("outside allowlist"))
        .isEqualTo(new FileDecision.Deny("outside allowlist"));
    assertThat(ContextDecision.block("classified"))
        .isEqualTo(new ContextDecision.Block("classified"));
    assertThat(PolicyDecision.deny("model not approved"))
        .isEqualTo(new PolicyDecision.Deny("model not approved"));
  }

  @Test
  void refusalsNeedAReason() {
    assertThatIllegalArgumentException().isThrownBy(() -> FileDecision.deny(" "));
    assertThatIllegalArgumentException().isThrownBy(() -> ContextDecision.block(""));
    assertThatIllegalArgumentException().isThrownBy(() -> PolicyDecision.deny("\t"));
    assertThatNullPointerException().isThrownBy(() -> PolicyDecision.deny(null));
    assertThatNullPointerException().isThrownBy(() -> FileDecision.deny(null));
    assertThatNullPointerException().isThrownBy(() -> ContextDecision.block(null));
  }
}
