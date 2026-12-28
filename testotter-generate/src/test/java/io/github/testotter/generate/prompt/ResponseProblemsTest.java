package io.github.testotter.generate.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.model.Level;
import io.github.testotter.spi.agent.AgentKind;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Every problem of an answer names its JSON path and becomes feedback for the retry. */
class ResponseProblemsTest {

  @TempDir private Path dir;

  private GenerationContext context;

  @BeforeEach
  void buildContext() {
    context = PromptFixture.context(dir);
  }

  private List<String> problems(final String text) {
    return PromptFixture.problems(context, text);
  }

  @Test
  void statusProblems() {
    assertThat(problems("{}")).containsExactly("status: missing");
    assertThat(problems("{\"status\": 1}")).containsExactly("status: must be a string");
    assertThat(problems("{\"status\": \" \"}")).containsExactly("status: must not be blank");
    assertThat(problems("{\"status\": \"done\"}"))
        .containsExactly("status: must be ok, ambiguous or cannot_implement, not done");
    assertThat(problems("{\"status\": \"ambiguous\"}"))
        .containsExactly("questions: an ambiguous answer needs at least one question");
    assertThat(problems("{\"status\": \"cannot_implement\", \"notes\": null}"))
        .containsExactly("notes: a cannot_implement answer needs notes that explain why");
  }

  @Test
  void okAnswerProblemsNameTheirPaths() {
    assertThat(
            problems(
                """
                {"status": "ok", "testClass": "com.acme.Other", "extra": 1,
                 "clauses": [{"id": "REFUND-001", "method": "a", "assertedThenSteps": [1, "2", 2]},
                             {"id": "REFUND-001", "method": "b", "assertedThenSteps": [2]},
                             {"id": "REFUND-009", "method": "c", "assertedThenSteps": []},
                             {"id": "nope", "method": "", "assertedThenSteps": [], "x": 0},
                             7]}
                """))
        .containsExactly(
            "extra: unknown key; the contract allows only clauses, notes, questions, source,"
                + " status, testClass",
            "testClass: must be com.acme.RefundSpecTest, not com.acme.Other",
            "source: missing",
            "clauses[0].assertedThenSteps[0]: 1 is not a Then step of REFUND-001 (Then steps: 2)",
            "clauses[0].assertedThenSteps[1]: must be a step index",
            "clauses[1].id: REFUND-001 is listed twice",
            "clauses[2].id: REFUND-009 is not a clause to implement",
            "clauses[3].x: unknown key; the contract allows only assertedThenSteps, id, method",
            "clauses[3].id: nope is not a clause ID",
            "clauses[3].method: must not be blank",
            "clauses[4]: must be an object",
            "clauses: missing REFUND-002");
  }

  @Test
  void missingOrWrongArraysAreProblems() {
    assertThat(
            problems(
                """
                {"status": "ok", "testClass": "com.acme.RefundSpecTest", "source": "s",
                 "clauses": [{"id": "REFUND-001", "method": "a"},
                             {"id": "REFUND-002", "method": "b", "assertedThenSteps": 2}],
                 "questions": {}}
                """))
        .containsExactly(
            "questions: must be an array",
            "clauses[0].assertedThenSteps: missing",
            "clauses[1].assertedThenSteps: must be an array");
    assertThat(
            problems(
                "{\"status\": \"ok\", \"testClass\": \"com.acme.RefundSpecTest\", \"source\": \"s\"}"))
        .containsExactly("clauses: missing");
  }

  @Test
  void questionProblemsNameTheirPaths() {
    assertThat(
            problems(
                """
                {"status": "ambiguous", "notes": 3,
                 "questions": [{"clause": "REFUND-001"}, {"clause": "REFUND-003", "question": "q", "y": 1}, "q"]}
                """))
        .containsExactly(
            "notes: must be a string",
            "questions[0].question: missing",
            "questions[1].y: unknown key; the contract allows only clause, question",
            "questions[1].clause: REFUND-003 is not a clause to implement",
            "questions[2]: must be an object",
            "questions: an ambiguous answer needs at least one question");
  }

  @Test
  void nullValuesAndEdgeNumbersAreProblems() {
    assertThat(
            problems(
                """
                {"status": "ok", "testClass": "com.acme.RefundSpecTest", "source": null,
                 "clauses": [{"id": "REFUND-001", "assertedThenSteps": [99999999999, 2.5]},
                             {"id": null, "method": "b", "assertedThenSteps": null}],
                 "questions": [{"question": "q"}]}
                """))
        .containsExactly(
            "questions[0].clause: missing",
            "source: missing",
            "clauses[0].method: missing",
            "clauses[0].assertedThenSteps[0]: must be a step index",
            "clauses[0].assertedThenSteps[1]: must be a step index",
            "clauses[1].id: missing",
            "clauses: missing REFUND-001",
            "clauses: missing REFUND-002");
    assertThat(
            problems(
                "{\"status\": \"ok\", \"testClass\": \"com.acme.RefundSpecTest\","
                    + " \"source\": \"s\", \"clauses\": null}"))
        .containsExactly("clauses: missing");
  }

  @Test
  void fencesThatDoNotWrapTheWholeAnswerAreNotRemoved() {
    assertThat(problems("```")).singleElement().asString().startsWith("answer: not a single");
    assertThat(problems("```{}```")).singleElement().asString().startsWith("answer: not a single");
    assertThat(problems("```json\n{}")).singleElement().asString().startsWith("answer: not a");
  }

  @Test
  void anInvalidResponseHasAtLeastOneProblem() {
    assertThatThrownBy(() -> new ParsedResponse.Invalid(List.of()))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessage("an invalid answer has at least one problem");
  }

  @Test
  void problemsBecomeRetryFeedbackInTheNextPrompt() {
    final List<String> problems = problems("{\"status\": \"ok\"}");

    final RenderedPrompt retry =
        new PromptRenderer(PromptFixture.chain())
            .render(
                new JavaLanguageAdapter().promptTemplate(Level.UNIT),
                context,
                new PromptOptions(
                    PromptFixture.TEST_CLASS, AgentKind.MODEL, Optional.empty(), 30, problems));

    assertThat(problems)
        .containsExactly("testClass: missing", "source: missing", "clauses: missing");
    assertThat(retry.userPrompt())
        .endsWith(
            """
            # Feedback on your previous answer

            Testotter rejected your previous answer. Fix these problems and answer again:

            1. testClass: missing
            2. source: missing
            3. clauses: missing
            """);
  }
}
