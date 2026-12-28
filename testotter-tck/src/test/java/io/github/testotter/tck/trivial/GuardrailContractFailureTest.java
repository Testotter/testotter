package io.github.testotter.tck.trivial;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.tck.GuardrailRuleContract;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link GuardrailRuleContract} fails broken guardrail rules. */
// These tests call the contract checks directly to prove that each one fails on a broken rule.
@SuppressWarnings("JUnitMethodInvoked")
class GuardrailContractFailureTest {

  private static GuardrailRuleContract contract(final GuardrailRule rule) {
    return new GuardrailRuleContract() {
      @Override
      protected GuardrailRule extension() {
        return rule;
      }
    };
  }

  private static ConfigurableRule reporting(final GuardrailViolation violation) {
    return new ConfigurableRule("X-TEST-001", Set.of(Level.UNIT), List.of(violation));
  }

  @Test
  void aRuleIdOutsideTheReservedFormatsFails() {
    for (final String ruleId :
        List.of(
            "T001",
            "G1",
            "X-test-001",
            "X-TEST-01",
            "XTEST-001",
            "X--001",
            "X-A--B-001",
            "X-A--001")) {
      assertThatThrownBy(
              contract(new ConfigurableRule(ruleId, Set.of(Level.UNIT), List.of()))
                  ::ruleIdHasTheReservedFormat)
          .as(ruleId)
          .isInstanceOf(AssertionError.class);
    }
  }

  @Test
  void aRuleForNoLevelFails() {
    assertThatThrownBy(
            contract(new ConfigurableRule("X-TEST-001", Set.of(), List.of()))::appliesToALevel)
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void aNonDeterministicRuleFails() {
    final List<Integer> calls = new ArrayList<>();
    final GuardrailRule rule =
        new ConfigurableRule("X-TEST-001", Set.of(Level.UNIT), List.of()) {
          @Override
          public List<GuardrailViolation> check(
              final GeneratedFileView file,
              final ClauseView clause,
              final EffectiveSteeringView steering) {
            calls.add(calls.size());
            return List.of(
                new GuardrailViolation("X-TEST-001", "call " + calls.size(), Optional.empty()));
          }
        };

    assertThatThrownBy(contract(rule)::checksAreDeterministic).isInstanceOf(AssertionError.class);
  }

  @Test
  void malformedViolationsFail() {
    final List<GuardrailRule> broken =
        List.of(
            reporting(new GuardrailViolation("X-TEST-002", "other rule", Optional.empty())),
            reporting(new GuardrailViolation("X-TEST-001", " ", Optional.empty())),
            reporting(new GuardrailViolation("X-TEST-001", "line zero", Optional.of(0))),
            new ConfigurableRule(
                "X-TEST-001", Set.of(Level.UNIT), Arrays.asList((GuardrailViolation) null)),
            new ConfigurableRule("X-TEST-001", Set.of(Level.UNIT), null));

    for (final GuardrailRule rule : broken) {
      assertThatThrownBy(contract(rule)::violationsAreWellFormed)
          .isInstanceOf(AssertionError.class);
    }
  }

  @Test
  void wellFormedViolationsPass() {
    final GuardrailRuleContract contract =
        contract(reporting(new GuardrailViolation("X-TEST-001", "fine", Optional.of(1))));

    assertThatCode(contract::violationsAreWellFormed).doesNotThrowAnyException();
  }

  @Test
  void aRuleUsingAFileApiFails() {
    assertThatThrownBy(contract(new StaticFileRule())::checksTouchNoFilesOrNetwork)
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("java/nio/file/Files");
  }

  @Test
  void aRuleReadingAFileAtRunTimeFails(@TempDir final Path dir) throws IOException {
    final Path file = Files.writeString(dir.resolve("secret.txt"), "x", StandardCharsets.UTF_8);

    assertThatThrownBy(contract(new RuntimeFileRule(file))::checksTouchNoFilesOrNetwork)
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("jdk.FileRead")
        .hasMessageContaining("secret.txt");
  }
}
