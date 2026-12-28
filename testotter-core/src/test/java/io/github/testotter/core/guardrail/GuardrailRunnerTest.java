package io.github.testotter.core.guardrail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.Level;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** {@link GuardrailRunner} merges built-in and extension rules (LLD §10.4, §23.4). */
class GuardrailRunnerTest {

  @Test
  void anExtensionRuleParticipatesAndViolationsAreMergedSortedAndUnique() {
    final GuardrailRunner runner =
        GuardrailRunner.create(
            List.of(FakeRules.steps(), FakeRules.sleeps()), List.of(FakeRules.extension(0)), 30);

    final List<GuardrailViolation> violations =
        runner.check(
            FakeRules.FILE,
            List.of(
                FakeRules.target("REFUND-001", Level.UNIT),
                FakeRules.target("REFUND-002", Level.UNIT)));

    assertThat(violations)
        .containsExactly(
            FakeRules.violation("X-TEST-001", "no Payment", 3),
            FakeRules.violation("G004", "do not sleep", 12),
            FakeRules.violation("G009", "steps of REFUND-001", null),
            FakeRules.violation("G009", "steps of REFUND-002", null));
    assertThat(GuardrailRunner.feedback(violations))
        .isEqualTo(FakeRules.golden("guardrails/feedback.txt"));
  }

  @Test
  void rulesRunOnlyForTheLevelsTheyApplyTo() {
    final FakeRule unitOnly =
        new FakeRule(
            "java-g099",
            "G099",
            0,
            Set.of(Level.UNIT),
            (ruleId, clause) -> List.of(FakeRules.violation(ruleId, "unit only", 1)));
    final GuardrailRunner runner =
        GuardrailRunner.create(
            List.of(FakeRules.sleeps(), unitOnly), List.of(FakeRules.extension(0)), 30);

    assertThat(
            runner.check(FakeRules.FILE, List.of(FakeRules.target("PAY-001", Level.INTEGRATION))))
        .extracting(GuardrailViolation::ruleId)
        .containsExactly("G004");
  }

  @Test
  void builtInsAreInitialisedWithTheTimeoutLimit() {
    final FakeRule builtIn = FakeRules.sleeps();
    final FakeRule extension = FakeRules.extension(0);

    GuardrailRunner.create(List.of(builtIn), List.of(extension), 12);

    assertThat(builtIn.settings).containsExactly(Map.of("maxTimeoutSeconds", "12"));
    assertThat(extension.settings).isEmpty();
  }

  @Test
  void theTimeoutLimitIsAtLeastOne() {
    assertThatThrownBy(() -> GuardrailRunner.create(List.of(), List.of(), 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void extensionsRunByOrderThenId() {
    final GuardrailRunner runner =
        GuardrailRunner.create(
            List.of(),
            List.of(
                FakeRules.failing("zeta", 0, new IllegalStateException("zeta")),
                FakeRules.failing("beta", 1, new IllegalStateException("beta")),
                FakeRules.failing("alpha", 0, new IllegalStateException("alpha"))),
            30);

    assertThatThrownBy(
            () -> runner.check(FakeRules.FILE, List.of(FakeRules.target("REFUND-001", Level.UNIT))))
        .hasMessageContaining("of extension alpha failed: alpha");
  }

  @Test
  void aFailingExtensionStopsTheUnitWithToe930() {
    final IllegalStateException cause = new IllegalStateException("boom");
    final GuardrailRunner runner =
        GuardrailRunner.create(List.of(), List.of(FakeRules.failing("broken", 0, cause)), 30);

    final TestotterException error =
        catchThrowableOfType(
            TestotterException.class,
            () ->
                runner.check(FakeRules.FILE, List.of(FakeRules.target("REFUND-001", Level.UNIT))));

    assertThat(error.code()).isEqualTo("TOE-930");
    assertThat(error.getMessage())
        .isEqualTo("guardrail rule X-TEST-002 of extension broken failed: boom");
    assertThat(error.hint()).contains("GuardrailRuleContract");
    assertThat(error.getCause()).isSameAs(cause);
  }

  @Test
  void anExtensionReturningNullStopsTheUnitWithToe930() {
    final FakeRule nullList =
        new FakeRule("nulls", "X-TEST-003", 0, Set.of(Level.UNIT), (ruleId, clause) -> null);
    final FakeRule nullElement =
        new FakeRule(
            "null-element",
            "X-TEST-004",
            0,
            Set.of(Level.UNIT),
            (ruleId, clause) -> Arrays.asList((GuardrailViolation) null));

    assertThat(nullFailure(nullList)).endsWith("failed: it returned null");
    assertThat(nullFailure(nullElement)).endsWith("failed: it returned null");
  }

  @Test
  void aFailingBuiltInIsAnInternalError() {
    final FakeRule builtIn = FakeRules.failing("java-g001", 0, new IllegalStateException("bug"));
    final GuardrailRunner runner = GuardrailRunner.create(List.of(builtIn), List.of(), 30);

    assertThatThrownBy(
            () -> runner.check(FakeRules.FILE, List.of(FakeRules.target("REFUND-001", Level.UNIT))))
        .isExactlyInstanceOf(IllegalStateException.class);
  }

  @Test
  void noViolationsGiveAnEmptyFeedbackList() {
    assertThat(GuardrailRunner.feedback(List.of())).isEmpty();
  }

  private static String nullFailure(final FakeRule rule) {
    final GuardrailRunner runner = GuardrailRunner.create(List.of(), List.of(rule), 30);
    return catchThrowableOfType(
            TestotterException.class,
            () -> runner.check(FakeRules.FILE, List.of(FakeRules.target("REFUND-001", Level.UNIT))))
        .getMessage();
  }
}
