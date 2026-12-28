package io.github.testotter.lang.java.guardrail;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * One clean and one violating fixture per built-in rule (plan T9.4): the clean fixture passes the
 * rule, the violating one gives the violations of {@code golden/guardrails/<rule>.txt}.
 */
class GuardrailFixturesTest {

  /** G009 checks the response: the violating fixture lists the wrong steps. */
  private static final List<Integer> WRONG_STEPS = List.of(3, 3, 1);

  @ParameterizedTest
  @ValueSource(
      strings = {
        "G001", "G002", "G003", "G004", "G005", "G006", "G007", "G008", "G009", "G010", "G011",
        "G012"
      })
  void theCleanFixturePasses(final String ruleId) {
    assertThat(Fixtures.check(ruleId, Fixtures.source(ruleId + "/clean.java"))).isEmpty();
  }

  static Stream<Arguments> violatingFixtures() {
    return Stream.of(
            "G001", "G002", "G003", "G004", "G005", "G006", "G007", "G008", "G009", "G010", "G011",
            "G012")
        .map(id -> Arguments.of(id, "G009".equals(id) ? WRONG_STEPS : Fixtures.THEN_STEPS));
  }

  @ParameterizedTest
  @MethodSource("violatingFixtures")
  void theViolatingFixtureGivesTheGoldenViolations(
      final String ruleId, final List<Integer> assertedThenSteps) {
    final String source = Fixtures.source(ruleId + "/violating.java");
    final List<GuardrailViolation> violations =
        Fixtures.rule(ruleId)
            .check(
                Fixtures.file(source), Fixtures.clauseView(assertedThenSteps), Fixtures.STEERING);

    assertThat(violations).isNotEmpty().allMatch(v -> v.ruleId().equals(ruleId));
    assertThat(Fixtures.render(violations))
        .isEqualTo(Fixtures.golden("guardrails/" + ruleId + ".txt"));
  }
}
