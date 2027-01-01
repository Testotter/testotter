package io.github.testotter.generate.prompt;

import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.generate.context.ContextPolicyChain;
import io.github.testotter.generate.context.GenerationContext;
import io.github.testotter.generate.context.Redacted;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.context.ContentKind;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.lang.PromptTemplate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Renders a prompt template of the language adapter for a generation context (LLD §10.3).
 *
 * <p>The template is markdown with {@code {{name}}} placeholders, replaced in one pass, so text
 * from the project is never scanned for placeholders. A first line that is an HTML comment is the
 * template's header and is left out. The line {@code <!-- testotter:user -->} splits the system
 * prompt (above) from the user prompt (below). The feedback of the previous attempt is appended to
 * the user prompt as a numbered list. The clause text passes the {@code SPEC} transform of the
 * policy chain, and each part of the prompt the {@code PROMPT} transform.
 */
public final class PromptRenderer {

  /** The line that separates the system prompt from the user prompt. */
  public static final String USER_MARKER = "<!-- testotter:user -->";

  private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{([A-Za-z]+)}}");

  private final ContextPolicyChain chain;

  /**
   * Creates the renderer.
   *
   * @param chain the context policy chain
   */
  public PromptRenderer(final ContextPolicyChain chain) {
    this.chain = chain;
  }

  /**
   * Renders a prompt.
   *
   * @param template the template, from {@code LanguageAdapter.promptTemplate}
   * @param context the generation context
   * @param options the agent and attempt options
   * @return the system and user prompt
   * @throws io.github.testotter.model.TestotterException {@code TOE-903} if the template has no
   *     marker or an unknown placeholder
   */
  public RenderedPrompt render(
      final PromptTemplate template, final GenerationContext context, final PromptOptions options) {
    final String text = withoutHeader(template.text().replace("\r\n", "\n").replace('\r', '\n'));
    final int marker = text.indexOf("\n" + USER_MARKER + "\n");
    if (marker < 0) {
      throw GenerateErrors.invalidTemplate(template.id(), "no line " + USER_MARKER);
    }
    final Redacted clauses =
        chain.transform(
            ClauseText.of(context.targets(), options.methodNames()),
            new ContentOrigin(ContentKind.SPEC, Optional.empty()));
    final Map<String, String> values = values(context, options, clauses.text());
    final Redacted system = redact(fill(template.id(), text.substring(0, marker + 1), values));
    String user = fill(template.id(), text.substring(marker + USER_MARKER.length() + 2), values);
    if (!options.feedback().isEmpty()) {
      user = user + "\n" + feedback(options.feedback());
    }
    final Redacted userPrompt = redact(user);
    return new RenderedPrompt(
        template.id(),
        system.text(),
        userPrompt.text(),
        clauses.redactions() + system.redactions() + userPrompt.redactions());
  }

  private static String withoutHeader(final String text) {
    if (text.startsWith("<!--")) {
      final int end = text.indexOf('\n');
      if (end >= 0 && text.substring(0, end).stripTrailing().endsWith("-->")) {
        return text.substring(end + 1);
      }
    }
    return text;
  }

  private Redacted redact(final String prompt) {
    return chain.transform(prompt, new ContentOrigin(ContentKind.PROMPT, Optional.empty()));
  }

  private static String fill(final String id, final String text, final Map<String, String> values) {
    final Matcher matcher = PLACEHOLDER.matcher(text);
    final StringBuilder out = new StringBuilder(text.length() * 2);
    while (matcher.find()) {
      final String value = values.get(matcher.group(1));
      if (value == null) {
        throw GenerateErrors.invalidTemplate(
            id, "unknown placeholder {{" + matcher.group(1) + "}}");
      }
      matcher.appendReplacement(out, Matcher.quoteReplacement(value));
    }
    matcher.appendTail(out);
    return out.toString();
  }

  private static Map<String, String> values(
      final GenerationContext context, final PromptOptions options, final String clauses) {
    final Map<String, String> values = new HashMap<>();
    values.put("testClass", options.testClass());
    values.put("specPath", context.spec().path().toString().replace('\\', '/'));
    values.put("maxTimeoutSeconds", String.valueOf(options.maxTimeoutSeconds()));
    values.put("output", output(options));
    values.put("steering", orNone(context.steering().renderedMarkdown().strip(), "None."));
    values.put("subject", java(context.subject().canonicalText()));
    values.put(
        "support",
        context.support().canonicalText().isBlank()
            ? "None."
            : java(context.support().canonicalText()));
    values.put(
        "existingClass",
        context.existingClassSource().map(PromptRenderer::java).orElse("None: create the class."));
    values.put("clauses", clauses.strip());
    return values;
  }

  private static String output(final PromptOptions options) {
    return options.agentKind() == AgentKind.CLI_AGENT
        ? "Write the JSON object, and nothing else, to the file `"
            + options.outputFile().orElseThrow()
            + "`. Do not print it, and change no other file."
        : "Reply with only the JSON object: no Markdown fence, no text before or after it.";
  }

  private static String feedback(final List<String> problems) {
    final StringBuilder text =
        new StringBuilder(
            """
            # Feedback on your previous answer

            Testotter rejected your previous answer. Fix these problems and answer again:

            """);
    for (int i = 0; i < problems.size(); i++) {
      text.append(i + 1).append(". ").append(problems.get(i)).append('\n');
    }
    return text.toString();
  }

  private static String java(final String source) {
    return "```java\n" + source.strip() + "\n```";
  }

  private static String orNone(final String text, final String none) {
    return text.isEmpty() ? none : text;
  }
}
