package io.github.testotter.tck.trivial;

import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.List;
import java.util.Set;

/** A configurable guardrail rule for the failure tests of the contract. */
class ConfigurableRule implements GuardrailRule {
  private final String ruleId;
  private final Set<Level> levels;
  private final List<GuardrailViolation> violations;

  ConfigurableRule(
      final String ruleId, final Set<Level> levels, final List<GuardrailViolation> violations) {
    this.ruleId = ruleId;
    this.levels = levels;
    this.violations = violations;
  }

  @Override
  public String id() {
    return "configurable-rule";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public String ruleId() {
    return ruleId;
  }

  @Override
  public Set<Level> appliesTo() {
    return levels;
  }

  @Override
  public List<GuardrailViolation> check(
      final GeneratedFileView file, final ClauseView clause, final EffectiveSteeringView steering) {
    return violations;
  }
}
