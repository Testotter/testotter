package io.github.testotter.spi.guardrail;

import io.github.testotter.model.Level;
import io.github.testotter.spi.TestotterExtension;
import java.util.List;
import java.util.Set;

/**
 * A deterministic, side-effect-free check on a generated file (LLD §10.4, §23.4). Built-in rules
 * are {@code G001} to {@code G012}; extension rules use {@code X-<org>-NNN}.
 */
public interface GuardrailRule extends TestotterExtension {

  /**
   * Returns the rule ID.
   *
   * @return the rule ID, such as {@code G004}
   */
  String ruleId();

  /**
   * Returns the levels this rule applies to.
   *
   * @return the levels
   */
  Set<Level> appliesTo();

  /**
   * Checks a generated file for one clause.
   *
   * @param file the generated file
   * @param clause the target clause
   * @param steering the effective steering of the clause
   * @return the violations, empty if the file passes
   */
  List<GuardrailViolation> check(
      GeneratedFileView file, ClauseView clause, EffectiveSteeringView steering);
}
