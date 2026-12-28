package io.github.testotter.agent.claudecode;

import io.github.testotter.spi.agent.AgentException;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * The result object that {@code claude -p --output-format json} prints (LLD §14.1).
 *
 * @param subtype the result subtype, {@code success} for a completed run
 * @param error whether {@code is_error} is true
 * @param detail the {@code result} text, or the joined error messages
 * @param turns the number of turns
 * @param inputTokens input tokens of every model, cache reads and writes included
 * @param outputTokens output tokens of every model
 * @param costUsd {@code total_cost_usd}
 * @param models the model IDs of {@code modelUsage}
 */
record CliResult(
    String subtype,
    boolean error,
    String detail,
    long turns,
    long inputTokens,
    long outputTokens,
    BigDecimal costUsd,
    List<String> models) {

  private static final JsonMapper JSON = JsonMapper.builder().build();
  private static final int MAX_DETAIL = 2000;

  /** Copies the models. */
  CliResult {
    models = List.copyOf(models);
  }

  /**
   * Tells whether the run completed without an error.
   *
   * @return whether the subtype is {@code success} and {@code is_error} is false
   */
  boolean succeeded() {
    return "success".equals(subtype) && !error;
  }

  /**
   * Parses the output of a finished run and checks that it succeeded.
   *
   * @param stdout the standard output
   * @param stderr the standard error, quoted (its end) in failures
   * @param exit the exit code
   * @param mask masks secrets in failure messages
   * @return the successful result
   * @throws AgentException if the run failed or printed no valid result
   */
  static CliResult checked(
      final String stdout, final String stderr, final int exit, final UnaryOperator<String> mask)
      throws AgentException {
    final String err = tail(stderr);
    final CliResult result;
    try {
      result = parse(stdout);
    } catch (final AgentException e) {
      if (exit != 0) {
        throw new AgentException(mask.apply("claude-code exited with " + exit + ": " + err), e);
      }
      throw new AgentException(
          mask.apply(err.isEmpty() ? e.getMessage() : e.getMessage() + ": " + err), e);
    }
    if (exit != 0 || !result.succeeded()) {
      final String detail = result.detail().isBlank() ? err : tail(result.detail());
      throw new AgentException(
          mask.apply(
              "claude-code failed ("
                  + (result.subtype().isEmpty() ? "no subtype" : result.subtype())
                  + (result.error() ? ", is_error" : "")
                  + ", exit "
                  + exit
                  + "): "
                  + detail),
          null);
    }
    return result;
  }

  private static String tail(final String text) {
    final String stripped = text.strip();
    return stripped.length() <= MAX_DETAIL
        ? stripped
        : "…" + stripped.substring(stripped.length() - MAX_DETAIL);
  }

  /**
   * Parses the standard output of the CLI. It is one result object; an array of messages (older
   * versions, or {@code --verbose}) is accepted and its last {@code result} element is used.
   *
   * @param stdout the standard output
   * @return the result
   * @throws AgentException if the output holds no result object or it has no valid usage
   */
  static CliResult parse(final String stdout) throws AgentException {
    final JsonNode root;
    try {
      root = JSON.readTree(stdout);
    } catch (final JacksonException e) {
      throw new AgentException("claude-code printed no JSON result", e);
    }
    final JsonNode result = resultOf(root);
    if (result == null) {
      throw new AgentException("claude-code printed no JSON result", null);
    }
    final JsonNode cost = result.path("total_cost_usd");
    if (!cost.isNumber() || cost.decimalValue().signum() < 0) {
      throw new AgentException("claude-code printed a result without total_cost_usd", null);
    }
    final List<String> errors = new ArrayList<>();
    for (final JsonNode e : result.path("errors")) {
      errors.add(e.asString(""));
    }
    final String detail =
        result.path("result").isString()
            ? result.path("result").asString()
            : String.join("; ", errors);
    final long[] tokens = tokens(result);
    final List<String> models = new ArrayList<>();
    for (final Map.Entry<String, JsonNode> model : result.path("modelUsage").properties()) {
      models.add(model.getKey());
    }
    return new CliResult(
        result.path("subtype").asString(""),
        result.path("is_error").asBoolean(false),
        detail,
        result.path("num_turns").asLong(0),
        tokens[0],
        tokens[1],
        cost.decimalValue(),
        models);
  }

  private static JsonNode resultOf(final JsonNode root) {
    if (root.isObject() && "result".equals(root.path("type").asString(""))) {
      return root;
    }
    JsonNode last = null;
    if (root.isArray()) {
      for (final JsonNode message : root) {
        if ("result".equals(message.path("type").asString(""))) {
          last = message;
        }
      }
    }
    return last;
  }

  /** Sums {@code modelUsage} over every model, or reads {@code usage} without it. */
  private static long[] tokens(final JsonNode result) throws AgentException {
    long input = 0;
    long output = 0;
    final JsonNode models = result.path("modelUsage");
    if (models.isObject() && !models.isEmpty()) {
      for (final JsonNode model : models) {
        input +=
            count(model, "inputTokens")
                + count(model, "cacheReadInputTokens")
                + count(model, "cacheCreationInputTokens");
        output += count(model, "outputTokens");
      }
    } else {
      final JsonNode usage = result.path("usage");
      input =
          count(usage, "input_tokens")
              + count(usage, "cache_creation_input_tokens")
              + count(usage, "cache_read_input_tokens");
      output = count(usage, "output_tokens");
    }
    return new long[] {input, output};
  }

  private static long count(final JsonNode node, final String field) throws AgentException {
    final long value = node.path(field).asLong(0);
    if (value < 0) {
      throw new AgentException("claude-code printed a negative " + field, null);
    }
    return value;
  }
}
