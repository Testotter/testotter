package io.github.testotter.agent.anthropic;

import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import java.util.ArrayList;
import java.util.List;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Request and response bodies of {@code POST /v1/messages} (LLD §14.1). */
final class MessagesApi {

  /** The API version the adapter is written against. */
  static final String VERSION = "2026-10-21";

  private static final JsonMapper JSON = JsonMapper.builder().build();

  private MessagesApi() {}

  /**
   * The request body: model, {@code max_tokens}, system prompt, one user message, and {@code
   * output_config.effort} and {@code temperature} only when they are set.
   */
  static String body(final AnthropicSettings settings, final AgentRequest request) {
    final ObjectNode body = JSON.createObjectNode();
    body.put("model", settings.model());
    body.put(
        "max_tokens",
        Math.min(request.maxOutputTokens(), settings.maxTokens().orElse(Integer.MAX_VALUE)));
    if (!request.systemPrompt().isEmpty()) {
      body.put("system", request.systemPrompt());
    }
    final ObjectNode message = body.putArray("messages").addObject();
    message.put("role", "user");
    message.put("content", request.userPrompt());
    settings.effort().ifPresent(effort -> body.putObject("output_config").put("effort", effort));
    settings.temperature().ifPresent(temperature -> body.put("temperature", temperature));
    return JSON.writeValueAsString(body);
  }

  /**
   * A successful response.
   *
   * @param text the text blocks, joined
   * @param model the model that answered
   * @param inputTokens input tokens, cache reads and writes included
   * @param outputTokens output tokens
   */
  record Answer(String text, String model, long inputTokens, long outputTokens) {}

  /**
   * Reads a successful response; only {@code text} blocks are used.
   *
   * @throws AgentException if the body is malformed or the model stopped for another reason than
   *     the end of its turn
   */
  static Answer answer(final String json, final String requestedModel) throws AgentException {
    final JsonNode root;
    try {
      root = JSON.readTree(json);
    } catch (final JacksonException e) {
      throw new AgentException("malformed Messages API response: " + e.getOriginalMessage(), e);
    }
    final String stop = root.path("stop_reason").asString("");
    if ("max_tokens".equals(stop)) {
      throw new AgentException("the answer was cut off at max_tokens", null);
    }
    if ("refusal".equals(stop)) {
      throw new AgentException(
          "the model refused the request ("
              + root.path("stop_details").path("category").asString("no category")
              + ")",
          null);
    }
    if (!"end_turn".equals(stop) && !"stop_sequence".equals(stop)) {
      throw new AgentException("unexpected stop_reason \"" + stop + "\"", null);
    }
    final List<String> texts = new ArrayList<>();
    for (final JsonNode block : root.path("content")) {
      if ("text".equals(block.path("type").asString(""))) {
        texts.add(block.path("text").asString(""));
      }
    }
    final JsonNode usage = root.path("usage");
    return new Answer(
        String.join("", texts),
        root.path("model").asString(requestedModel),
        usage.path("input_tokens").asLong(0)
            + usage.path("cache_creation_input_tokens").asLong(0)
            + usage.path("cache_read_input_tokens").asLong(0),
        usage.path("output_tokens").asLong(0));
  }

  /**
   * Describes an error response: {@code HTTP <status> <error.type>: <error.message>}.
   *
   * @param status the HTTP status
   * @param json the body
   * @return the description
   */
  static String error(final int status, final String json) {
    String detail;
    try {
      final JsonNode error = JSON.readTree(json).path("error");
      detail =
          error.path("type").asString("unknown_error")
              + ": "
              + error.path("message").asString("no message");
    } catch (final JacksonException e) {
      detail = "unreadable error body";
    }
    return "HTTP " + status + " " + detail;
  }
}
