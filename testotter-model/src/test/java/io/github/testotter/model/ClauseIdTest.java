package io.github.testotter.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class ClauseIdTest {

  @ParameterizedTest
  @ValueSource(strings = {"REFUND-003", "A1-12345", "AB-123", "ABCDEFGHIJKLMNOP-001"})
  void acceptsValidIds(final String text) {
    assertThat(new ClauseId(text).value()).isEqualTo(text);
    assertThat(ClauseId.isValid(text)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "refund-003",
        "R-1",
        "TOOLONGPREFIXXXXX-001",
        "R-001",
        "1A-001",
        "REFUND-03",
        "REFUND-123456",
        "REFUND_003",
        " REFUND-003",
        ""
      })
  void rejectsInvalidIds(final String text) {
    assertThat(ClauseId.isValid(text)).isFalse();
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new ClauseId(text))
        .withMessageContaining("invalid clause ID");
  }

  @Test
  void rejectsNull() {
    assertThatNullPointerException().isThrownBy(() -> new ClauseId(null));
  }

  @Test
  void printsAsItsValue() {
    assertThat(new ClauseId("REFUND-003")).hasToString("REFUND-003");
  }

  @Test
  void equalityIsByValue() {
    assertThat(new ClauseId("REFUND-003")).isEqualTo(new ClauseId("REFUND-003"));
  }
}
