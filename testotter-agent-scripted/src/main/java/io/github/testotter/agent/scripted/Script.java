package io.github.testotter.agent.scripted;

import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import java.math.BigDecimal;
import java.util.Optional;
import tools.jackson.databind.JsonNode;

/**
 * Reads a script envelope (LLD §14.1): {@code {"response": …, "usage": {"inputTokens",
 * "outputTokens", "costUsd"}, "modelId": …}}.
 */
final class Script {

  private Script() {}

  /**
   * Converts an envelope into a response.
   *
   * @param root the parsed envelope
   * @return the response
   * @throws IllegalArgumentException if the envelope is malformed
   */
  static AgentResponse response(final JsonNode root) {
    if (!root.isObject() || !root.has("response")) {
      throw new IllegalArgumentException("expected an object with \"response\"");
    }
    final JsonNode response = root.get("response");
    final String text =
        response.isString()
            ? response.asString()
            : ScriptedAgentAdapter.JSON.writeValueAsString(response);
    final JsonNode modelId = root.get("modelId");
    if (modelId != null && !modelId.isString()) {
      throw new IllegalArgumentException("\"modelId\" must be a string");
    }
    return new AgentResponse(
        text,
        Optional.empty(),
        usage(root.get("usage")),
        modelId == null ? "scripted" : modelId.asString());
  }

  private static Usage usage(final JsonNode usage) {
    if (usage == null) {
      return Usage.ZERO;
    }
    if (!usage.isObject()) {
      throw new IllegalArgumentException("\"usage\" must be an object");
    }
    return new Usage(
        count(usage, "inputTokens"), count(usage, "outputTokens"), cost(usage.get("costUsd")));
  }

  private static long count(final JsonNode usage, final String name) {
    final JsonNode value = usage.get(name);
    if (value == null) {
      return 0;
    }
    if (!value.isIntegralNumber()) {
      throw new IllegalArgumentException("\"" + name + "\" must be a whole number");
    }
    return value.longValue();
  }

  /** A decimal number, written as a JSON number or string. */
  private static BigDecimal cost(final JsonNode value) {
    if (value == null) {
      return BigDecimal.ZERO;
    }
    if (value.isNumber()) {
      return value.decimalValue();
    }
    if (value.isString()) {
      return new BigDecimal(value.asString());
    }
    throw new IllegalArgumentException("\"costUsd\" must be a number");
  }
}
