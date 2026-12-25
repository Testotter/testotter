package io.github.testotter.tck.trivial;

import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.tck.GuardrailRuleContract;
import java.util.List;
import java.util.Set;

/** A trivial guardrail rule passes {@link GuardrailRuleContract}. */
class TrivialGuardrailRuleTest extends GuardrailRuleContract {

  @Override
  protected GuardrailRule extension() {
    return new Trivial();
  }

  private static final class Trivial implements GuardrailRule {
    @Override
    public String id() {
      return "trivial-guardrail-rule";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public String ruleId() {
      return "T001";
    }

    @Override
    public Set<Level> appliesTo() {
      return Set.of(Level.UNIT);
    }

    @Override
    public List<GuardrailViolation> check(
        final GeneratedFileView file,
        final ClauseView clause,
        final EffectiveSteeringView steering) {
      return List.of();
    }
  }
}
