package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.guardrail.GuardrailRunner;
import io.github.testotter.core.guardrail.GuardrailTarget;
import io.github.testotter.generate.prompt.AgentAnswer;
import io.github.testotter.generate.prompt.ClauseAnswer;
import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.spi.lang.CompileError;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestOutcome;
import io.github.testotter.spi.lang.TestStatus;
import java.util.ArrayList;
import java.util.List;

/**
 * Validates one valid {@code ok} answer (LLD §10.5): guardrails, compile, then run the tests of the
 * target clauses. Every check sends its problems back to the agent; a pending clause whose red test
 * passes in TDD mode fails the unit at once (the behaviour already exists).
 */
final class AttemptValidator {

  /** The detail of a pending clause whose test passes in TDD mode. */
  static final String ALREADY_PASSES =
      "the pending clause already passes; remove its pending marker";

  private final LanguageAdapter language;
  private final ProjectLayout layout;
  private final GuardrailRunner guardrails;
  private final GenerationSettings settings;
  private final StrengthCheck strength;

  AttemptValidator(
      final LanguageAdapter language,
      final ProjectLayout layout,
      final GuardrailRunner guardrails,
      final GenerationSettings settings,
      final StrengthCheck strength) {
    this.language = language;
    this.layout = layout;
    this.guardrails = guardrails;
    this.settings = settings;
    this.strength = strength;
  }

  /** The generated file of an answer: the planned file with the answer's source. */
  static GeneratedFile file(final UnitFrame frame, final AgentAnswer answer) {
    return new GeneratedFile(frame.plannedPath(), answer.source().orElseThrow());
  }

  Verdict validate(final UnitFrame frame, final AgentAnswer answer, final PhaseClock clock) {
    final GeneratedFile file = file(frame, answer);
    final List<GuardrailViolation> violations =
        guardrails.check(
            new GeneratedFileView(
                file.path(), file.source(), frame.plannedPath(), frame.managedRoot()),
            targets(frame, answer));
    if (!violations.isEmpty()) {
      return new Verdict.Retry(violations.stream().map(AttemptValidator::violation).toList());
    }
    final long compiling = clock.start();
    final List<CompileError> errors = language.compile(List.of(file), layout).errors();
    clock.stop(PhaseClock.Phase.COMPILE, compiling);
    if (!errors.isEmpty()) {
      return new Verdict.Retry(errors.stream().map(AttemptValidator::compileError).toList());
    }
    if (frame.unit().spec().level() == Level.INTEGRATION && !settings.runIntegration()) {
      return new Verdict.Passed(List.of(), false);
    }
    final List<String> ids =
        answer.clauses().stream().map(clause -> frame.testId(clause.method())).toList();
    final long running = clock.start();
    final List<TestOutcome> outcomes = language.run(ids, layout, settings.testTimeout()).outcomes();
    clock.stop(PhaseClock.Phase.RUN, running);
    return judge(frame, answer, file, outcomes);
  }

  /** Compares the outcomes with the expectation: pass, or fail for a pending clause in TDD. */
  private Verdict judge(
      final UnitFrame frame,
      final AgentAnswer answer,
      final GeneratedFile file,
      final List<TestOutcome> outcomes) {
    final List<String> feedback = new ArrayList<>();
    for (int i = 0; i < outcomes.size(); i++) {
      final ClauseAnswer clause = answer.clauses().get(i);
      final TestOutcome outcome = outcomes.get(i);
      if (!frame.expectsRed(clause.id())) {
        if (outcome.status() != TestStatus.PASSED) {
          feedback.add(outcome.testId() + " " + outcome.status() + reason(outcome));
        }
      } else if (outcome.status() == TestStatus.PASSED) {
        return new Verdict.Rejected(clause.id(), ALREADY_PASSES);
      } else if (outcome.status() == TestStatus.SKIPPED) {
        feedback.add(
            outcome.testId()
                + " was skipped, but the pending clause "
                + clause.id().value()
                + " needs a test that runs and fails against the current implementation"
                + reason(outcome));
      }
    }
    if (feedback.isEmpty()) {
      feedback.addAll(strength.check(file, outcomes.stream().map(TestOutcome::testId).toList()));
    }
    return feedback.isEmpty() ? new Verdict.Passed(outcomes, true) : new Verdict.Retry(feedback);
  }

  private static List<GuardrailTarget> targets(final UnitFrame frame, final AgentAnswer answer) {
    return answer.clauses().stream()
        .map(clause ->
            new GuardrailTarget(
                new ClauseView(
                    frame.unit().specPath(),
                    frame.unit().spec().level(),
                    frame.target(clause.id()).orElseThrow().clause(),
                    clause.assertedThenSteps(),
                    frame.allowedTypes()),
                frame.steering().get(clause.id()).view()))
        .toList();
  }

  private static String violation(final GuardrailViolation violation) {
    return violation.ruleId()
        + violation.line().map(line -> " (line " + line + ")").orElse("")
        + ": "
        + violation.message();
  }

  private static String compileError(final CompileError error) {
    return "compile error "
        + error.file().toString().replace('\\', '/')
        + ":"
        + error.line()
        + ": "
        + error.message();
  }

  private static String reason(final TestOutcome outcome) {
    final StringBuilder text = new StringBuilder();
    outcome.failureMessage().ifPresent(message -> text.append(": ").append(message));
    outcome
        .stackTrace()
        .ifPresent(trace -> text.append('\n').append(trace.indent(3).stripTrailing()));
    return text.toString();
  }
}
