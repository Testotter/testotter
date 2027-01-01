package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.generate.prompt.AgentAnswer;
import io.github.testotter.generate.prompt.AnswerStatus;
import io.github.testotter.generate.prompt.ParsedResponse;
import io.github.testotter.generate.prompt.RenderedPrompt;
import io.github.testotter.generate.prompt.ResponseExpectation;
import io.github.testotter.generate.prompt.ResponseParser;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.AgentCallOutcome;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.policy.AgentCallView;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The validation loop of one unit (LLD §10.5): render, check the budget, call the agent, parse,
 * validate; retry with the problems as feedback until {@code agent.maxAttempts}.
 */
final class ValidationLoop {

  private final Prompts prompts;
  private final AgentSession session;
  private final BudgetTracker budget;
  private final AttemptValidator validator;
  private final GenerationSettings settings;
  private final PromptDump dump;

  ValidationLoop(
      final Prompts prompts,
      final AgentSession session,
      final BudgetTracker budget,
      final AttemptValidator validator,
      final GenerationSettings settings,
      final PromptDump dump) {
    this.prompts = prompts;
    this.session = session;
    this.budget = budget;
    this.validator = validator;
    this.settings = settings;
    this.dump = dump;
  }

  UnitOutcome run(final UnitFrame frame, final GenerationContext context, final PhaseClock clock) {
    return new Attempts(frame, context, clock).run();
  }

  /** The state of one unit's attempts. */
  private final class Attempts {
    private final UnitFrame frame;
    private final GenerationContext context;
    private final PhaseClock clock;
    private final List<String> clauseIds;
    private final UnitResults results;
    private Usage usage = Usage.ZERO;
    private int made;
    private List<String> feedback = List.of();

    Attempts(final UnitFrame frame, final GenerationContext context, final PhaseClock clock) {
      this.frame = frame;
      this.context = context;
      this.clock = clock;
      this.clauseIds = frame.clauseIdValues();
      this.results = new UnitResults(frame);
    }

    UnitOutcome run() {
      while (true) {
        final RenderedPrompt prompt = prompts.render(frame, context, feedback);
        final Optional<String> refusal = budget.refusal(prompt.chars());
        if (refusal.isPresent()) {
          return made == 0
              ? end(results.all(ClauseStatus.SKIPPED, refusal))
              : end(failed(refusal.get() + "; " + lastProblem()));
        }
        made++;
        dump.prompt(frame.unit().specPath(), made, prompt);
        final int redactions = context.redactions() + prompt.redactions();
        final AgentCallView view =
            session.view(
                context.files().stream().map(file -> file.toString().replace('\\', '/')).toList(),
                prompt.chars());
        final AgentResponse response;
        final long calling = clock.start();
        try {
          response =
              session.call(
                  prompt,
                  view,
                  clauseIds,
                  redactions,
                  Map.of("clauseIds", String.join(",", clauseIds), "attempt", "" + made),
                  budget.maxOutputTokens(prompt.chars()));
        } catch (AgentException e) {
          return end(failed("agent call failed: " + e.getMessage()));
        } finally {
          clock.stop(PhaseClock.Phase.AGENT, calling);
        }
        dump.response(frame.unit().specPath(), made, response.rawText());
        budget.spend(response.usage());
        usage = add(usage, response.usage());
        final Optional<UnitOutcome> outcome = judge(new Call(response, view, redactions));
        if (outcome.isPresent()) {
          return outcome.get();
        }
      }
    }

    /** The unit's outcome after this answer, or empty to try again. */
    private Optional<UnitOutcome> judge(final Call call) {
      final ParsedResponse parsed =
          ResponseParser.parse(
              call.response().rawText(),
              new ResponseExpectation(frame.testClass(), context.targets(), frame.methodNames()));
      if (parsed instanceof ParsedResponse.Invalid invalid) {
        return retry(invalid.problems(), call);
      }
      final AgentAnswer answer = ((ParsedResponse.Valid) parsed).answer();
      if (answer.status() == AnswerStatus.AMBIGUOUS) {
        record(call, AgentCallOutcome.AMBIGUOUS);
        return Optional.of(
            outcome(results.ambiguous(answer.questions()), Optional.empty(), answer));
      }
      if (answer.status() == AnswerStatus.CANNOT_IMPLEMENT) {
        record(call, AgentCallOutcome.FAILED);
        return Optional.of(
            end(failed("the agent cannot implement it: " + answer.notes().orElse(""))));
      }
      final Verdict verdict = validator.validate(frame, answer, clock);
      if (verdict instanceof Verdict.Retry retry) {
        return retry(retry.feedback(), call);
      }
      if (verdict instanceof Verdict.Rejected rejected) {
        record(call, AgentCallOutcome.FAILED);
        feedback = List.of(rejected.reason());
        return Optional.of(end(results.rejected(rejected.clause(), rejected.reason())));
      }
      final Verdict.Passed passed = (Verdict.Passed) verdict;
      record(call, AgentCallOutcome.ACCEPTED);
      return Optional.of(
          outcome(
              results.accepted(passed.ran()),
              Optional.of(
                  new AcceptedUnit(
                      passed.merged(),
                      answer,
                      session.adapterId(),
                      call.response().modelId(),
                      frame.template().id(),
                      passed.outcomes(),
                      passed.ran())),
              answer));
    }

    private Optional<UnitOutcome> retry(final List<String> problems, final Call call) {
      feedback = problems;
      final boolean last = made >= settings.maxAttempts();
      record(call, last ? AgentCallOutcome.FAILED : AgentCallOutcome.RETRY);
      return last
          ? Optional.of(end(failed("failed after " + made + " attempt(s): " + lastProblem())))
          : Optional.empty();
    }

    private void record(final Call call, final AgentCallOutcome outcome) {
      session.record(call.view(), clauseIds, call.redactions(), call.response(), outcome);
    }

    private String lastProblem() {
      return feedback.isEmpty() ? "" : feedback.get(0).lines().findFirst().orElse("");
    }

    private List<ClauseResult> failed(final String detail) {
      return results.all(ClauseStatus.FAILED, Optional.of(detail));
    }

    private UnitOutcome end(final List<ClauseResult> clauses) {
      return new UnitOutcome(
          frame.unit(),
          withResolved(clauses),
          Optional.empty(),
          List.of(),
          feedback,
          made,
          usage,
          clock.timings(),
          frame.prepared().write(),
          frame.prepared().resolved());
    }

    private List<ClauseResult> withResolved(final List<ClauseResult> clauses) {
      final List<ClauseResult> all = new ArrayList<>(frame.prepared().results());
      all.addAll(clauses);
      return all;
    }

    private UnitOutcome outcome(
        final List<ClauseResult> clauses,
        final Optional<AcceptedUnit> accepted,
        final AgentAnswer answer) {
      return new UnitOutcome(
          frame.unit(),
          withResolved(clauses),
          accepted,
          answer.questions(),
          List.of(),
          made,
          usage,
          clock.timings(),
          accepted.map(AcceptedUnit::file).or(() -> frame.prepared().write()),
          frame.prepared().resolved());
    }
  }

  /** One agent call: its response and what the audit record needs. */
  private record Call(AgentResponse response, AgentCallView view, int redactions) {}

  static Usage add(final Usage a, final Usage b) {
    return new Usage(
        a.inputTokens() + b.inputTokens(),
        a.outputTokens() + b.outputTokens(),
        a.costUsd().add(b.costUsd()));
  }
}
