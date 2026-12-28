package io.github.testotter.generate.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The parser accepts answers that follow the output contract and names every problem. */
class ResponseParserTest {

  private static final ClauseId ONE = new ClauseId("REFUND-001");
  private static final ClauseId TWO = new ClauseId("REFUND-002");
  private static final String OK =
      """
      {"status": "ok", "testClass": "com.acme.RefundSpecTest", "source": "class RefundSpecTest {}",
       "clauses": [{"id": "REFUND-001", "method": "full", "assertedThenSteps": [2]},
                   {"id": "REFUND-002", "method": "none", "assertedThenSteps": []}],
       "notes": "done"}
      """;

  @TempDir private Path dir;

  private GenerationContext context;

  @BeforeEach
  void buildContext() {
    context = PromptFixture.context(dir);
  }

  private List<String> problems(final String text) {
    return PromptFixture.problems(context, text);
  }

  private AgentAnswer answer(final String text) {
    return PromptFixture.answer(context, text);
  }

  @Test
  void anOkAnswerIsRead() {
    final AgentAnswer answer = answer(OK);

    assertThat(answer.status()).isEqualTo(AnswerStatus.OK);
    assertThat(answer.testClass()).contains("com.acme.RefundSpecTest");
    assertThat(answer.source()).contains("class RefundSpecTest {}");
    assertThat(answer.clauses())
        .containsExactly(
            new ClauseAnswer(ONE, "full", List.of(2)), new ClauseAnswer(TWO, "none", List.of()));
    assertThat(answer.questions()).isEmpty();
    assertThat(answer.notes()).contains("done");
  }

  @Test
  void oneMarkdownFenceAroundTheAnswerIsAccepted() {
    assertThat(answer("```json\n" + OK + "```\n").status()).isEqualTo(AnswerStatus.OK);
    assertThat(problems("```\n```")).hasSize(1);
  }

  @Test
  void ambiguousAndCannotImplementAnswersAreRead() {
    final AgentAnswer ambiguous =
        answer(
            """
            {"status": "ambiguous", "questions": [{"clause": "REFUND-002", "question": "Which day?"}]}
            """);
    final AgentAnswer cannot = answer("{\"status\": \"cannot_implement\", \"notes\": \"no API\"}");

    assertThat(ambiguous.questions()).containsExactly(new Question(TWO, "Which day?"));
    assertThat(ambiguous.clauses()).isEmpty();
    assertThat(ambiguous.testClass()).isEmpty();
    assertThat(cannot.status()).isEqualTo(AnswerStatus.CANNOT_IMPLEMENT);
    assertThat(cannot.notes()).contains("no API");
    assertThat(AnswerStatus.CANNOT_IMPLEMENT.wireName()).isEqualTo("cannot_implement");
  }

  @Test
  void textThatIsNotOneJsonObjectIsAProblem() {
    assertThat(problems("Here is the test: {}"))
        .singleElement()
        .asString()
        .startsWith("answer: not a single JSON object: ");
    assertThat(problems("{} {}"))
        .singleElement()
        .asString()
        .startsWith("answer: not a single JSON object");
    assertThat(problems("[1]")).containsExactly("answer: not a single JSON object");
    assertThat(problems("")).containsExactly("answer: not a single JSON object");
    assertThat(problems("{\"status\": \"ok\", \"status\": \"ok\"}"))
        .singleElement()
        .asString()
        .contains("Duplicate");
  }
}
