package io.github.testotter.generate.orchestrate;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.TestOutcome;
import java.util.List;
import java.util.Objects;

/** What the validation of one attempt found (LLD §10.5). */
public sealed interface Verdict permits Verdict.Passed, Verdict.Retry, Verdict.Rejected {

  /**
   * The attempt passed every check.
   *
   * @param outcomes the test outcomes, empty if the tests were not run
   * @param ran whether the tests were run (integration tests only with {@code runIntegration})
   * @param merged the merged managed class
   */
  record Passed(List<TestOutcome> outcomes, boolean ran, MergedFile merged) implements Verdict {
    /** Copies the outcomes and rejects a missing class. */
    public Passed {
      outcomes = List.copyOf(outcomes);
      Objects.requireNonNull(merged, "merged");
    }
  }

  /**
   * The attempt failed a check; the problems go back to the agent.
   *
   * @param feedback one entry per problem
   */
  record Retry(List<String> feedback) implements Verdict {
    /** Copies the feedback. */
    public Retry {
      feedback = List.copyOf(feedback);
    }
  }

  /**
   * The unit fails without another attempt, because of one clause.
   *
   * @param clause the clause
   * @param reason why
   */
  record Rejected(ClauseId clause, String reason) implements Verdict {
    /** Rejects missing components. */
    public Rejected {
      Objects.requireNonNull(clause, "clause");
      Objects.requireNonNull(reason, "reason");
    }
  }
}
