package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.prompt.Question;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/** The result of every target clause of a unit for each way a unit ends (LLD §10.5). */
final class UnitResults {

  /** The detail of an accepted integration clause that was not run. */
  static final String NOT_RUN = "compiled, not run (generate.runIntegration is false)";

  private final UnitFrame frame;

  UnitResults(final UnitFrame frame) {
    this.frame = frame;
  }

  /** Every target with one status and detail. */
  List<ClauseResult> all(final ClauseStatus status, final Optional<String> detail) {
    return frame.clauseIds().stream().map(id -> result(id, status, detail)).toList();
  }

  /** Every target accepted; integration clauses that were not run say so. */
  List<ClauseResult> accepted(final boolean ran) {
    return all(ClauseStatus.ACCEPTED, ran ? Optional.empty() : Optional.of(NOT_RUN));
  }

  /** Every target ambiguous, with its own questions. */
  List<ClauseResult> ambiguous(final List<Question> questions) {
    final Map<ClauseId, String> asked =
        questions.stream()
            .collect(
                Collectors.groupingBy(
                    Question::clause,
                    Collectors.mapping(Question::question, Collectors.joining(" "))));
    return frame.clauseIds().stream()
        .map(id ->
            result(
                id,
                ClauseStatus.AMBIGUOUS,
                Optional.of(
                    asked.getOrDefault(id, "the agent asked about other clauses of the unit"))))
        .toList();
  }

  /** Every target failed because of one clause. */
  List<ClauseResult> rejected(final ClauseId clause, final String reason) {
    return frame.clauseIds().stream()
        .map(id ->
            result(
                id,
                ClauseStatus.FAILED,
                Optional.of(
                    id.equals(clause) ? reason : "not written: " + clause.value() + " failed")))
        .toList();
  }

  private ClauseResult result(
      final ClauseId id, final ClauseStatus status, final Optional<String> detail) {
    return new ClauseResult(frame.unit().specPath(), id, status, detail);
  }
}
