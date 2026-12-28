package io.github.testotter.core.guardrail;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Rules, targets and files for the runner tests. */
final class FakeRules {

  static final Path ROOT = Path.of("src/testotterTest/java");
  static final Path PLANNED = ROOT.resolve("com/acme/RefundServiceSpecTest.java");
  static final GeneratedFileView FILE =
      new GeneratedFileView(PLANNED, "class RefundServiceSpecTest {}", PLANNED, ROOT);
  static final EffectiveSteeringView STEERING =
      new EffectiveSteeringView("", "sha256:0", List.of());

  private FakeRules() {}

  static GuardrailTarget target(final String id, final Level level) {
    final Clause clause =
        new Clause(
            new ClauseId(id),
            "title",
            List.of(),
            Optional.empty(),
            List.of(),
            Optional.empty(),
            Optional.empty(),
            new SourceRange(1, 1),
            Map.of());
    return new GuardrailTarget(
        new ClauseView("specs/refund.md", level, clause, List.of(), Set.of()), STEERING);
  }

  static GuardrailViolation violation(
      final String ruleId, final String message, final Integer line) {
    return new GuardrailViolation(ruleId, message, Optional.ofNullable(line));
  }

  /** G004 reports a sleep at line 12 for every clause, so it appears once. */
  static FakeRule sleeps() {
    return new FakeRule(
        "java-g004",
        "G004",
        0,
        Set.of(Level.UNIT, Level.INTEGRATION),
        (ruleId, clause) -> List.of(violation(ruleId, "do not sleep", 12)));
  }

  /** G009 reports the clause's missing steps, without a line. */
  static FakeRule steps() {
    return new FakeRule(
        "java-g009",
        "G009",
        0,
        Set.of(Level.UNIT, Level.INTEGRATION),
        (ruleId, clause) ->
            List.of(violation(ruleId, "steps of " + clause.clause().id().value(), null)));
  }

  /** The extension rule X-TEST-001 forbids the word "Payment" at line 3, for unit clauses only. */
  static FakeRule extension(final int order) {
    return new FakeRule(
        "test-rules",
        "X-TEST-001",
        order,
        Set.of(Level.UNIT),
        (ruleId, clause) -> List.of(violation(ruleId, "no Payment", 3)));
  }

  static FakeRule failing(final String id, final int order, final RuntimeException error) {
    return new FakeRule(
        id,
        "X-TEST-002",
        order,
        Set.of(Level.UNIT),
        (ruleId, clause) -> {
          throw error;
        });
  }

  static String golden(final String name) {
    try (InputStream in = FakeRules.class.getResourceAsStream("/golden/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new IllegalStateException(e);
    }
  }
}
