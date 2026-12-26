package io.github.testotter.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

/** Error codes and hints (LLD §17). */
class TestotterExceptionTest {

  @Test
  void carriesCodeMessageHintAndCause() {
    final IllegalStateException cause = new IllegalStateException("io");
    final TestotterException e = new TestotterException("TOE-101", "bad lock", "delete it", cause);

    assertThat(e.code()).isEqualTo("TOE-101");
    assertThat(e).hasMessage("bad lock").hasCause(cause);
    assertThat(e.hint()).isEqualTo("delete it");
    assertThat(new TestotterException("TOE-102", "m", "h")).hasNoCause();
  }

  @Test
  void rejectsInvalidCodesAndNulls() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new TestotterException("TOE-1", "m", "h"))
        .withMessage("invalid error code 'TOE-1': expected TOE-nnn");
    assertThatNullPointerException().isThrownBy(() -> new TestotterException(null, "m", "h"));
    assertThatNullPointerException().isThrownBy(() -> new TestotterException("TOE-101", null, "h"));
    assertThatNullPointerException().isThrownBy(() -> new TestotterException("TOE-101", "m", null));
  }
}
