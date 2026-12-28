package io.github.testotter.generate.orchestrate;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.TestOutcome;
import io.github.testotter.spi.lang.TestStatus;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Judges the test outcomes of an attempt (LLD §10.5): every test must pass, except that a pending
 * target in TDD mode must fail; then the strength check runs.
 */
final class OutcomeJudge {

  /** The detail of a pending clause whose test passes in TDD mode. */
  static final String ALREADY_PASSES =
      "the pending clause already passes; remove its pending marker";

  private final StrengthCheck strength;

  OutcomeJudge(final StrengthCheck strength) {
    this.strength = strength;
  }

  /** Compares the outcomes with the expectation: pass, or fail for a pending clause in TDD. */
  Verdict judge(
      final UnitFrame frame,
      final Map<String, ClauseId> tests,
      final MergedFile merged,
      final List<TestOutcome> outcomes) {
    final List<String> feedback = new ArrayList<>();
    for (final TestOutcome outcome : outcomes) {
      final ClauseId clause = tests.get(outcome.testId());
      if (!frame.expectsRed(clause)) {
        if (outcome.status() != TestStatus.PASSED) {
          feedback.add(outcome.testId() + " " + outcome.status() + reason(outcome));
        }
      } else if (outcome.status() == TestStatus.PASSED) {
        return new Verdict.Rejected(clause, ALREADY_PASSES);
      } else if (outcome.status() == TestStatus.SKIPPED) {
        feedback.add(
            outcome.testId()
                + " was skipped, but the pending clause "
                + clause.value()
                + " needs a test that runs and fails against the current implementation"
                + reason(outcome));
      }
    }
    if (feedback.isEmpty()) {
      feedback.addAll(
          strength.check(
              new GeneratedFile(frame.file(), merged.source().orElseThrow()),
              outcomes.stream().map(TestOutcome::testId).toList()));
    }
    return feedback.isEmpty()
        ? new Verdict.Passed(outcomes, true, merged)
        : new Verdict.Retry(feedback);
  }

  static String reason(final TestOutcome outcome) {
    final StringBuilder text = new StringBuilder();
    outcome.failureMessage().ifPresent(message -> text.append(": ").append(message));
    outcome
        .stackTrace()
        .ifPresent(trace -> text.append('\n').append(trace.indent(3).stripTrailing()));
    return text.toString();
  }
}
