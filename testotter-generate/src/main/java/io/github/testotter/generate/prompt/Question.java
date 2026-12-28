package io.github.testotter.generate.prompt;

import io.github.testotter.model.ClauseId;
import java.util.Objects;

/**
 * An open question of an agent answer (LLD §10.3).
 *
 * @param clause the clause the question is about
 * @param question the question
 */
public record Question(ClauseId clause, String question) {
  /** Rejects missing components. */
  public Question {
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(question, "question");
  }
}
