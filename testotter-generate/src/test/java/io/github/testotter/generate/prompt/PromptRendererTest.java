package io.github.testotter.generate.prompt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.ExampleTable;
import io.github.testotter.model.SourceRange;
import io.github.testotter.model.Step;
import io.github.testotter.model.StepKind;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.lang.PromptTemplate;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The renderer fills placeholders once, splits the prompt and adds output and feedback. */
class PromptRendererTest {

  private static final PromptOptions MODEL =
      new PromptOptions("com.acme.ATest", AgentKind.MODEL, Optional.empty(), 30, List.of());

  @TempDir private Path dir;

  private static RenderedPrompt render(
      final String template, final GenerationContext context, final PromptOptions options) {
    return new PromptRenderer(PromptFixture.chain())
        .render(new PromptTemplate("test@1", template), context, options);
  }

  private static GenerationContext minimal(
      final GenerationContext base, final List<Clause> targets) {
    return new GenerationContext(
        base.spec(),
        targets,
        new EffectiveSteering(List.of(), "", "sha256:s"),
        new SubjectModel("class A {{testClass}} {}", "sha256:1", List.of(), List.of()),
        new SupportIndex(" ", "sha256:2", List.of(), List.of()),
        Optional.empty(),
        base.budget(),
        List.of(),
        0);
  }

  @Test
  void aCliAgentIsToldWhereToWriteTheJson() {
    final RenderedPrompt prompt =
        render(
            "{{output}}\n<!-- testotter:user -->\n{{testClass}}\n",
            PromptFixture.context(dir),
            new PromptOptions(
                "com.acme.ATest",
                AgentKind.CLI_AGENT,
                Optional.of("out/answer.json"),
                30,
                List.of()));

    assertThat(prompt.systemPrompt())
        .isEqualTo(
            "Write the JSON object, and nothing else, to the file `out/answer.json`. Do not print"
                + " it, and change no other file.\n");
    assertThat(prompt.userPrompt()).isEqualTo("com.acme.ATest\n");
  }

  @Test
  void feedbackIsAppendedAsANumberedList() {
    final RenderedPrompt prompt =
        render(
            "s\n<!-- testotter:user -->\nu\n",
            PromptFixture.context(dir),
            new PromptOptions(
                "com.acme.ATest",
                AgentKind.MODEL,
                Optional.empty(),
                30,
                List.of("status: missing", "G004: no {{Thread.sleep}}")));

    assertThat(prompt.userPrompt())
        .isEqualTo(
            """
            u

            # Feedback on your previous answer

            Testotter rejected your previous answer. Fix these problems and answer again:

            1. status: missing
            2. G004: no {{Thread.sleep}}
            """);
  }

  @Test
  void valuesAreNotScannedForPlaceholdersAndEmptyPartsSayNone() {
    final GenerationContext context = minimal(PromptFixture.context(dir), List.of());

    final RenderedPrompt prompt =
        render(
            "<!-- header -->\ns\n<!-- testotter:user -->\n{{subject}}|{{support}}|{{steering}}|"
                + "{{existingClass}}|{{clauses}}|{{maxTimeoutSeconds}}\n",
            context,
            MODEL);

    assertThat(prompt.systemPrompt()).isEqualTo("s\n");
    assertThat(prompt.userPrompt())
        .isEqualTo(
            "```java\nclass A {{testClass}} {}\n```|None.|None.|None: create the class.||30\n");
  }

  @Test
  void clauseTextShowsProseTablesNotesAndThenSteps() {
    final Clause clause =
        new Clause(
            new ClauseId("REFUND-007"),
            "Partial refunds",
            List.of(
                new Step(StepKind.GIVEN, "an order of <amount>", 3),
                new Step(StepKind.PROSE, "Refunds are rounded down.", 4),
                new Step(StepKind.THEN, "the refund is <refund>", 5),
                new Step(StepKind.AND, "the order is closed", 6),
                new Step(StepKind.BUT, "the password=x is kept", 7)),
            Optional.of(
                new ExampleTable(List.of("amount", "refund"), List.of(List.of("1|0", "0")), 8)),
            List.of("Use Orders.amount."),
            Optional.empty(),
            Optional.empty(),
            new SourceRange(1, 10),
            Map.of());
    final Clause noThen =
        new Clause(
            new ClauseId("REFUND-008"),
            "Prose only",
            List.of(new Step(StepKind.PROSE, "Nothing to assert.", 12)),
            Optional.empty(),
            List.of(),
            Optional.empty(),
            Optional.empty(),
            new SourceRange(11, 12),
            Map.of());

    final RenderedPrompt prompt =
        render(
            "s\n<!-- testotter:user -->\n{{clauses}}\n",
            minimal(PromptFixture.context(dir), List.of(clause, noThen)),
            MODEL);

    assertThat(prompt.userPrompt())
        .isEqualTo(
            """
            ## REFUND-007 Partial refunds

            - [0] Given an order of <amount>
            - [1] Refunds are rounded down.
            - [2] Then the refund is <refund>
            - [3] And the order is closed
            - [4] But the password=[REDACTED] is kept

            Examples:

            | amount | refund |
            | --- | --- |
            | 1\\|0 | 0 |

            Implementation notes:

            - Use Orders.amount.

            Steps to assert (`assertedThenSteps`): 2, 3, 4

            ## REFUND-008 Prose only

            - [0] Nothing to assert.

            Steps to assert (`assertedThenSteps`): none
            """);
    assertThat(prompt.redactions()).isEqualTo(1);
  }

  @Test
  void theWholePromptIsRedacted() {
    final RenderedPrompt prompt =
        render(
            "token: abc\n<!-- testotter:user -->\nsecret=x\n", PromptFixture.context(dir), MODEL);

    assertThat(prompt.systemPrompt()).isEqualTo("token: [REDACTED]\n");
    assertThat(prompt.userPrompt()).isEqualTo("secret=[REDACTED]\n");
    assertThat(prompt.redactions()).isEqualTo(2);
  }

  @Test
  void aBrokenTemplateIsToe903() {
    final GenerationContext context = PromptFixture.context(dir);

    final TestotterException noMarker =
        catchThrowableOfType(
            TestotterException.class, () -> render("{{output}}\n", context, MODEL));
    final TestotterException unknown =
        catchThrowableOfType(
            TestotterException.class,
            () -> render("{{nope}}\n<!-- testotter:user -->\nu\n", context, MODEL));

    assertThat(noMarker.code()).isEqualTo("TOE-903");
    assertThat(noMarker)
        .hasMessage("prompt template test@1 cannot be rendered: no line <!-- testotter:user -->");
    final TestotterException onlyAHeader =
        catchThrowableOfType(
            TestotterException.class, () -> render("<!-- header -->", context, MODEL));

    assertThat(unknown).hasMessageEndingWith("unknown placeholder {{nope}}");
    assertThat(onlyAHeader).hasMessageEndingWith("no line <!-- testotter:user -->");
  }

  @Test
  void crlfTemplatesAndAHeaderWithoutEndAreAccepted() {
    final RenderedPrompt prompt =
        render(
            "<!-- open\r\ns\r\n<!-- testotter:user -->\r\nu\r\n",
            PromptFixture.context(dir),
            MODEL);

    assertThat(prompt.systemPrompt()).isEqualTo("<!-- open\ns\n");
    assertThat(prompt.userPrompt()).isEqualTo("u\n");
  }

  @Test
  void aCliAgentNeedsAnOutputFile() {
    assertThatIllegalArgumentException()
        .isThrownBy(
            () -> new PromptOptions("a.B", AgentKind.CLI_AGENT, Optional.empty(), 30, List.of()));
  }
}
