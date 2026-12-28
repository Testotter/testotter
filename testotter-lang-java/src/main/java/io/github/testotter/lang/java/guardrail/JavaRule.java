package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.Node;
import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;

/**
 * Base of the built-in Java guardrail rules (LLD §10.4). The extension ID is {@code java-} and the
 * lower-case rule ID; every rule applies to both levels. A source that does not parse is reported
 * once, by G001; the other rules then report nothing.
 */
abstract class JavaRule implements GuardrailRule {

  private final String ruleId;

  JavaRule(final String ruleId) {
    this.ruleId = ruleId;
  }

  @Override
  public final String id() {
    return "java-" + ruleId.toLowerCase(Locale.ROOT);
  }

  @Override
  public final String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public final String ruleId() {
    return ruleId;
  }

  @Override
  public final Set<Level> appliesTo() {
    return Set.of(Level.UNIT, Level.INTEGRATION);
  }

  @Override
  public final List<GuardrailViolation> check(
      final GeneratedFileView file, final ClauseView clause, final EffectiveSteeringView steering) {
    final JavaFile.Parsed parsed = JavaFile.parse(file.source());
    return parsed
        .file()
        .map(java -> check(java, file, clause, steering))
        .orElseGet(() -> unparseable(file, parsed));
  }

  /**
   * Checks a file that parses.
   *
   * @param java the parsed file
   * @param file the generated file
   * @param clause the target clause
   * @param steering the effective steering
   * @return the violations
   */
  abstract List<GuardrailViolation> check(
      JavaFile java, GeneratedFileView file, ClauseView clause, EffectiveSteeringView steering);

  /**
   * Checks a file that does not parse.
   *
   * @param file the generated file
   * @param parsed the parse problem
   * @return the violations; none, except for G001
   */
  List<GuardrailViolation> unparseable(final GeneratedFileView file, final JavaFile.Parsed parsed) {
    return List.of();
  }

  /** A violation at the first line of a node. */
  final GuardrailViolation at(final Node node, final String message) {
    return new GuardrailViolation(ruleId, message, Ast.line(node));
  }

  /** A violation at a line, if known. */
  final GuardrailViolation at(final Optional<Integer> line, final String message) {
    return new GuardrailViolation(ruleId, message, line);
  }
}
