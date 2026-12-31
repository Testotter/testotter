package io.github.testotter.generate.orchestrate;

import io.github.testotter.core.guardrail.GuardrailRunner;
import io.github.testotter.core.guardrail.GuardrailTarget;
import io.github.testotter.generate.prompt.AgentAnswer;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.spi.lang.CompileError;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.MergeResult;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestOutcome;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Validates one valid {@code ok} answer (LLD §10.5): guardrails, compile, then run the tests of the
 * target clauses. Every check sends its problems back to the agent; a pending clause whose red test
 * passes in TDD mode fails the unit at once (the behaviour already exists).
 */
final class AttemptValidator {

  private final LanguageAdapter language;
  private final ProjectLayout layout;
  private final GuardrailRunner guardrails;
  private final GenerationSettings settings;
  private final OutcomeJudge judge;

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
    this.judge = new OutcomeJudge(strength);
  }

  /** The generated file of an answer: the planned file with the answer's source. */
  static GeneratedFile file(final UnitFrame frame, final AgentAnswer answer) {
    return new GeneratedFile(frame.plannedPath(), answer.source().orElseThrow());
  }

  /**
   * Validates an answer: guardrails on the agent's class, then merge it into the managed class,
   * compile the merged class and run the target tests, or every clause test when the agent changed
   * fixture code (LLD §10.5, §10.6).
   */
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
    final MergeResult result = language.merge(frame.merge(file.source()));
    if (!result.problems().isEmpty()) {
      return new Verdict.Retry(result.problems());
    }
    final MergedFile merged =
        new MergedFile(frame.file(), result.source(), result.fixtureChanged(), result.tests());
    final ProjectLayout levelLayout = layout.forLevel(frame.unit().spec().level());
    final long compiling = clock.start();
    final List<CompileError> errors =
        language
            .compile(
                List.of(new GeneratedFile(frame.file(), result.source().orElseThrow())),
                levelLayout)
            .errors();
    clock.stop(PhaseClock.Phase.COMPILE, compiling);
    if (!errors.isEmpty()) {
      return new Verdict.Retry(errors.stream().map(AttemptValidator::compileError).toList());
    }
    if (frame.unit().spec().level() == Level.INTEGRATION && !settings.runIntegration()) {
      return new Verdict.Passed(List.of(), false, merged);
    }
    final Map<String, ClauseId> tests = new LinkedHashMap<>();
    frame.clauseIds().forEach(id -> tests.put(result.tests().get(id), id));
    if (result.fixtureChanged()) {
      result
          .tests()
          .forEach((id, test) -> {
            if (!frame.redAllowed().contains(id)) {
              tests.putIfAbsent(test, id);
            }
          });
    }
    final long running = clock.start();
    final List<TestOutcome> outcomes =
        language.run(List.copyOf(tests.keySet()), levelLayout, settings.testTimeout()).outcomes();
    clock.stop(PhaseClock.Phase.RUN, running);
    return judge.judge(frame, tests, merged, outcomes);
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
}
