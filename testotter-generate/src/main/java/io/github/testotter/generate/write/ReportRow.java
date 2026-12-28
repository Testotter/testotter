package io.github.testotter.generate.write;

import io.github.testotter.spi.generate.ClauseResult;
import java.util.List;
import java.util.Objects;

/**
 * One clause of the generation report (LLD §10.7).
 *
 * @param result the clause's result
 * @param attempts the agent calls of its unit
 * @param questions the agent's questions about it, for an ambiguous clause
 * @param feedback the last problems of its unit, for a failed clause
 * @param fixtureChanged whether the agent changed the fixture code of its class
 */
public record ReportRow(
    ClauseResult result,
    int attempts,
    List<String> questions,
    List<String> feedback,
    boolean fixtureChanged) {

  /** Rejects a missing result and copies the lists. */
  public ReportRow {
    Objects.requireNonNull(result, "result");
    questions = List.copyOf(questions);
    feedback = List.copyOf(feedback);
  }
}
