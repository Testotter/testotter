package io.github.testotter.generate.prompt;

import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.core.StreamReadFeature;
import tools.jackson.databind.DeserializationFeature;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Parses and validates an agent answer against the output contract (LLD §10.3). A model's answer is
 * its text; a CLI agent's answer is the content of {@code AgentRequest.expectedOutputFile}.
 *
 * <p>The trimmed text must be one JSON object, optionally inside one Markdown code fence. Keys are
 * checked against the contract: unknown and duplicate keys are problems. Each problem names its
 * JSON path, so the list can go back to the agent as feedback.
 */
public final class ResponseParser {

  private static final JsonMapper JSON =
      JsonMapper.builder()
          .enable(StreamReadFeature.STRICT_DUPLICATE_DETECTION)
          .enable(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
          .build();

  private ResponseParser() {}

  /**
   * Parses an answer.
   *
   * @param text the answer text
   * @param expected the planned test class and the target clauses
   * @return the valid answer, or the problems
   */
  public static ParsedResponse parse(final String text, final ResponseExpectation expected) {
    final JsonNode root;
    try {
      root = JSON.readTree(withoutFence(text.strip()));
    } catch (JacksonException e) {
      return new ParsedResponse.Invalid(
          List.of("answer: not a single JSON object: " + e.getOriginalMessage()));
    }
    if (!root.isObject()) {
      return new ParsedResponse.Invalid(List.of("answer: not a single JSON object"));
    }
    return new AnswerReader(expected).read(root);
  }

  /** The text inside one Markdown code fence around the whole answer, or the text itself. */
  private static String withoutFence(final String text) {
    final int start = text.indexOf('\n');
    if (start >= 0 && text.startsWith("```") && text.endsWith("```")) {
      return text.substring(start + 1, text.length() - 3);
    }
    return text;
  }
}
