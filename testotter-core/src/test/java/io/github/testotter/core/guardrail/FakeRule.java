package io.github.testotter.core.guardrail;

import io.github.testotter.model.Level;
import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiFunction;

/** A guardrail rule whose check is a function of the rule ID and clause; records its settings. */
final class FakeRule implements GuardrailRule {
  private final String id;
  private final String ruleId;
  private final int order;
  private final Set<Level> levels;
  private final BiFunction<String, ClauseView, List<GuardrailViolation>> check;
  final List<Map<String, String>> settings = new ArrayList<>();

  FakeRule(
      final String id,
      final String ruleId,
      final int order,
      final Set<Level> levels,
      final BiFunction<String, ClauseView, List<GuardrailViolation>> check) {
    this.id = id;
    this.ruleId = ruleId;
    this.order = order;
    this.levels = levels;
    this.check = check;
  }

  @Override
  public String id() {
    return id;
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public int order() {
    return order;
  }

  @Override
  public void init(final ExtensionContext ctx) {
    settings.add(ctx.settings());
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
    return check.apply(ruleId, clause);
  }
}
