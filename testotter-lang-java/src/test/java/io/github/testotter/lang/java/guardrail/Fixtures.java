package io.github.testotter.lang.java.guardrail;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.SourceRange;
import io.github.testotter.model.Step;
import io.github.testotter.model.StepKind;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.spi.guardrail.SteeringLint;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

/** Inputs for the guardrail tests: clause {@code REFUND-001} of {@code specs/refund.md}. */
final class Fixtures {

  static final Path ROOT = Path.of("src/testotterTest/java");
  static final Path PLANNED = ROOT.resolve("com/acme/RefundServiceSpecTest.java");

  /** Then steps: 3, and the And/But steps 5 and 6 after it; step 1 continues a Given. */
  static final List<Step> STEPS =
      List.of(
          new Step(StepKind.GIVEN, "a purchase 29 days ago", 4),
          new Step(StepKind.AND, "a paid invoice", 5),
          new Step(StepKind.WHEN, "the customer asks for a refund", 6),
          new Step(StepKind.THEN, "the refund is accepted", 7),
          new Step(StepKind.PROSE, "Note: the ledger is updated.", 8),
          new Step(StepKind.AND, "one refund is recorded", 9),
          new Step(StepKind.BUT, "no fee is charged", 10));

  static final List<Integer> THEN_STEPS = List.of(3, 5, 6);

  /** The steering lints: the assertj example of LLD §7.1 and one of every other check. */
  static final EffectiveSteeringView STEERING =
      steering(
          List.of(
              new SteeringLint("assertj.no-hamcrest", "forbidImport", "org.hamcrest.*"),
              new SteeringLint(
                  "assertj.no-junit-asserts",
                  "forbidCall",
                  "org.junit.jupiter.api.Assertions.assert*"),
              new SteeringLint(
                  "junit.no-nested", "forbidAnnotation", "org.junit.jupiter.api.Nested"),
              new SteeringLint("junit.no-tags", "forbidAnnotation", "org.junit.jupiter.api.Tag"),
              new SteeringLint("assertj.required", "requireImport", "org.assertj.core.api.*"),
              new SteeringLint("timeouts.short", "maxTimeoutSeconds", "10")));

  private Fixtures() {}

  static EffectiveSteeringView steering(final List<SteeringLint> lints) {
    return new EffectiveSteeringView("## Steering\n", "sha256:0", lints);
  }

  static Clause clause(final String id, final List<Step> steps) {
    return new Clause(
        new ClauseId(id),
        "Refund within 30 days",
        steps,
        Optional.empty(),
        List.of(),
        Optional.empty(),
        Optional.empty(),
        new SourceRange(3, 10),
        Map.of());
  }

  static ClauseView clauseView(final List<Integer> assertedThenSteps) {
    return new ClauseView(
        "specs/refund.md",
        Level.UNIT,
        clause("REFUND-001", STEPS),
        assertedThenSteps,
        Set.of(
            "com.acme.RefundService", "com.acme.support.Money", "com.acme.support.PaymentsDriver"));
  }

  static GeneratedFileView file(final String source) {
    return new GeneratedFileView(PLANNED, source, PLANNED, ROOT);
  }

  /** Reads a fixture of {@code src/test/resources/guardrails}. */
  static String source(final String name) {
    return resource("/guardrails/" + name);
  }

  /** Reads a golden file of {@code src/test/resources/golden}. */
  static String golden(final String name) {
    return resource("/golden/" + name);
  }

  private static String resource(final String name) {
    try (InputStream in = Fixtures.class.getResourceAsStream(name)) {
      if (in == null) {
        throw new IllegalArgumentException("no resource " + name);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static GuardrailRule rule(final String ruleId) {
    return JavaGuardrails.rules().stream()
        .filter(rule -> rule.ruleId().equals(ruleId))
        .findFirst()
        .orElseThrow();
  }

  static List<GuardrailViolation> check(final String ruleId, final String source) {
    return rule(ruleId).check(file(source), clauseView(THEN_STEPS), STEERING);
  }

  /** Renders violations one per line: {@code <line>: <message>}, {@code -} without a line. */
  static String render(final List<GuardrailViolation> violations) {
    return violations.stream()
        .map(v -> v.line().map(String::valueOf).orElse("-") + ": " + v.message() + "\n")
        .collect(Collectors.joining());
  }
}
