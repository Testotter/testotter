package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class SpiVersionRangeTest {

  @Test
  void parsesHalfOpenRange() {
    assertThat(SpiVersionRange.parse("[1.0,2.0)"))
        .isEqualTo(new SpiVersionRange("1.0", true, Optional.of("2.0"), false));
  }

  @Test
  void parsesUnboundedRangeWithSpaces() {
    assertThat(SpiVersionRange.parse(" ( 0.9 , ) "))
        .isEqualTo(new SpiVersionRange("0.9", false, Optional.empty(), false));
  }

  @ParameterizedTest
  @CsvSource({
    "'[1.0,2.0)', 1.0, true",
    "'[1.0,2.0)', 1.9.9, true",
    "'[1.0,2.0)', 2.0, false",
    "'[1.0,2.0)', 0.9, false",
    "'(1.0,2.0]', 1.0, false",
    "'(1.0,2.0]', 2, true",
    "'(1.0,2.0]', 2.0.1, false",
    "'[1.0,)', 99.0, true",
    "'[1,1]', 1.0.0, true"
  })
  void containsRespectsBounds(final String range, final String version, final boolean expected) {
    assertThat(SpiVersionRange.parse(range).contains(version)).isEqualTo(expected);
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "1.0", "[1.0]", "[1.0,2.0", "1.0,2.0)", "[a,b)", "[,2.0)", "{1,2}"})
  void rejectsMalformedRanges(final String text) {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> SpiVersionRange.parse(text))
        .withMessageContaining("invalid SPI version range");
  }

  @Test
  void rejectsUpperBelowLower() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> SpiVersionRange.parse("[2.0,1.0)"))
        .withMessageContaining("below");
  }

  @Test
  void rejectsMalformedVersion() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> SpiVersionRange.parse("[1.0,2.0)").contains("1.x"))
        .withMessageContaining("invalid version");
  }
}
