package io.github.testotter.generate.prompt;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A valid agent answer (LLD §10.3). For {@code ok}, {@code testClass} and {@code source} are
 * present and {@code clauses} has one entry per target clause.
 *
 * @param status the status
 * @param testClass the test class, for {@code ok}
 * @param source the complete source of the test class, for {@code ok}
 * @param clauses the implemented clauses, for {@code ok}, in answer order
 * @param questions the open questions, non-empty for {@code ambiguous}
 * @param notes the free text, required for {@code cannot_implement}
 */
public record AgentAnswer(
    AnswerStatus status,
    Optional<String> testClass,
    Optional<String> source,
    List<ClauseAnswer> clauses,
    List<Question> questions,
    Optional<String> notes) {
  /** Rejects missing components and copies the lists. */
  public AgentAnswer {
    Objects.requireNonNull(status, "status");
    Objects.requireNonNull(testClass, "testClass");
    Objects.requireNonNull(source, "source");
    clauses = List.copyOf(clauses);
    questions = List.copyOf(questions);
    Objects.requireNonNull(notes, "notes");
  }
}
