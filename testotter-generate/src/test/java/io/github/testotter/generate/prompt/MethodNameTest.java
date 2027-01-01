package io.github.testotter.generate.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.lang.PromptTemplate;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The prompt names each clause's test method, and the parser rejects another (plan T10.10). */
class MethodNameTest {

  @TempDir private Path dir;

  private static Map<ClauseId, String> names(final List<Clause> targets) {
    return targets.stream()
        .collect(
            Collectors.toMap(
                Clause::id, clause -> "method" + clause.id().value().replace("-", "")));
  }

  private static String answer(final List<Clause> targets, final String method) {
    final String clauses =
        targets.stream()
            .map(clause -> {
              final String steps =
                  ClauseText.thenSteps(clause).stream()
                      .map(String::valueOf)
                      .collect(Collectors.joining(", "));
              final String name =
                  method.isEmpty() ? "method" + clause.id().value().replace("-", "") : method;
              return "{\"id\": \"%s\", \"method\": \"%s\", \"assertedThenSteps\": [%s]}"
                  .formatted(clause.id().value(), name, steps);
            })
            .collect(Collectors.joining(", "));
    return "{\"status\": \"ok\", \"testClass\": \"%s\", \"source\": \"class A {}\", \"clauses\": [%s]}"
        .formatted(PromptFixture.TEST_CLASS, clauses);
  }

  @Test
  void theClauseBlockNamesTheMethod() {
    final var context = PromptFixture.context(dir);
    final Map<ClauseId, String> names = names(context.targets());

    final RenderedPrompt prompt =
        new PromptRenderer(PromptFixture.chain())
            .render(
                new PromptTemplate("test@1", "s\n<!-- testotter:user -->\n{{clauses}}\n"),
                context,
                new PromptOptions(
                    PromptFixture.TEST_CLASS,
                    AgentKind.MODEL,
                    Optional.empty(),
                    30,
                    List.of(),
                    names));

    for (final Clause clause : context.targets()) {
      assertThat(prompt.userPrompt()).contains("Test method: `" + names.get(clause.id()) + "`\n");
    }
  }

  @Test
  void withoutNamesTheAgentChooses() {
    final var context = PromptFixture.context(dir);

    final RenderedPrompt prompt =
        new PromptRenderer(PromptFixture.chain())
            .render(
                new PromptTemplate("test@1", "s\n<!-- testotter:user -->\n{{clauses}}\n"),
                context,
                new PromptOptions(
                    PromptFixture.TEST_CLASS, AgentKind.MODEL, Optional.empty(), 30, List.of()));

    assertThat(prompt.userPrompt()).doesNotContain("Test method:");
  }

  @Test
  void anotherMethodNameIsAProblem() {
    final List<Clause> targets = PromptFixture.context(dir).targets();
    final ResponseExpectation expected =
        new ResponseExpectation(PromptFixture.TEST_CLASS, targets, names(targets));

    final ParsedResponse wrong = ResponseParser.parse(answer(targets, "refunds"), expected);
    final ParsedResponse right = ResponseParser.parse(answer(targets, ""), expected);

    assertThat(wrong).isInstanceOf(ParsedResponse.Invalid.class);
    assertThat(((ParsedResponse.Invalid) wrong).problems())
        .contains(
            "clauses[0].method: must be method"
                + targets.get(0).id().value().replace("-", "")
                + ", not refunds");
    assertThat(right).isInstanceOf(ParsedResponse.Valid.class);
  }
}
