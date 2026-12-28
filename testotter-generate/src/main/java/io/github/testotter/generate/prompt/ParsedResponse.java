package io.github.testotter.generate.prompt;

import java.util.List;
import java.util.Objects;

/** The result of parsing an agent answer: valid, or the problems to send back (LLD §10.3). */
public sealed interface ParsedResponse permits ParsedResponse.Valid, ParsedResponse.Invalid {

  /**
   * The answer follows the output contract.
   *
   * @param answer the answer
   */
  record Valid(AgentAnswer answer) implements ParsedResponse {
    /** Rejects a missing answer. */
    public Valid {
      Objects.requireNonNull(answer, "answer");
    }
  }

  /**
   * The answer breaks the output contract.
   *
   * @param problems one line per problem, {@code <path>: <message>}, in document order; the
   *     orchestrator sends them back as {@code PromptOptions.feedback}
   */
  record Invalid(List<String> problems) implements ParsedResponse {
    /** Rejects an empty list and copies it. */
    public Invalid {
      problems = List.copyOf(problems);
      if (problems.isEmpty()) {
        throw new IllegalArgumentException("an invalid answer has at least one problem");
      }
    }
  }
}
