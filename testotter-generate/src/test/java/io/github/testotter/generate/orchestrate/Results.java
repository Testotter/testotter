package io.github.testotter.generate.orchestrate;

import java.util.List;

/** Short views of a run's clause results for assertions. */
final class Results {

  private Results() {}

  /** {@code <clause ID> <status>} per clause, by spec path and clause ID. */
  static List<String> statuses(final OrchestrationResult result) {
    return result.clauses().stream()
        .map(clause -> clause.clause().value() + " " + clause.status())
        .toList();
  }

  /** The detail of the clause result at an index, or the empty string. */
  static String detail(final OrchestrationResult result, final int index) {
    return result.clauses().get(index).detail().orElse("");
  }
}
