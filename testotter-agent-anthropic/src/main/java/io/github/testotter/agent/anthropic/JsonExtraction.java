package io.github.testotter.agent.anthropic;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Finds the JSON object in a model answer (LLD §14.1): the first opening brace that starts a
 * complete, valid JSON object, whether in a fenced code block or in the raw text.
 */
final class JsonExtraction {

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private JsonExtraction() {}

  /**
   * Returns the first JSON object of a text.
   *
   * @param text the model answer
   * @return the object's text exactly as written, or the whole text if it has no JSON object
   */
  static String firstObject(final String text) {
    for (int start = text.indexOf('{'); start >= 0; start = text.indexOf('{', start + 1)) {
      final int end = end(text, start);
      if (end > 0 && valid(text.substring(start, end))) {
        return text.substring(start, end);
      }
    }
    return text;
  }

  /** The index after the brace closing the one at {@code start}, or -1; strings are skipped. */
  private static int end(final String text, final int start) {
    int depth = 0;
    int i = start;
    while (i < text.length()) {
      final char c = text.charAt(i);
      if (c == '"') {
        i = afterString(text, i);
        continue;
      }
      if (c == '{') {
        depth++;
      } else if (c == '}') {
        depth--;
        if (depth == 0) {
          return i + 1;
        }
      }
      i++;
    }
    return -1;
  }

  /** The index after the string that opens at {@code open}, or the text length. */
  private static int afterString(final String text, final int open) {
    int i = open + 1;
    while (i < text.length()) {
      final char c = text.charAt(i);
      if (c == '"') {
        return i + 1;
      }
      i += c == '\\' ? 2 : 1;
    }
    return text.length();
  }

  private static boolean valid(final String candidate) {
    try {
      return JSON.readTree(candidate).isObject();
    } catch (final JacksonException e) {
      return false;
    }
  }
}
