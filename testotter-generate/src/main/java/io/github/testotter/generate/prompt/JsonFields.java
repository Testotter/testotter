package io.github.testotter.generate.prompt;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import tools.jackson.databind.JsonNode;

/** Reads typed fields of an answer and collects a problem for every field that is wrong. */
final class JsonFields {

  private final List<String> problems = new ArrayList<>();

  /** The problems found so far, in the order found. */
  List<String> problems() {
    return List.copyOf(problems);
  }

  void problem(final String path, final String message) {
    problems.add(path + ": " + message);
  }

  void unknownKeys(final JsonNode node, final String prefix, final Set<String> allowed) {
    for (final String key : node.propertyNames()) {
      if (!allowed.contains(key)) {
        problem(
            prefix + key,
            "unknown key; the contract allows only "
                + String.join(", ", allowed.stream().sorted().toList()));
      }
    }
  }

  Optional<String> requiredText(final JsonNode node, final String path) {
    if (node == null || node.isNull()) {
      problem(path, "missing");
      return Optional.empty();
    }
    return text(node, path);
  }

  Optional<String> optionalText(final JsonNode root, final String key) {
    final JsonNode node = root.get(key);
    return node == null || node.isNull() ? Optional.empty() : text(node, key);
  }

  private Optional<String> text(final JsonNode node, final String path) {
    if (!node.isString()) {
      problem(path, "must be a string");
      return Optional.empty();
    }
    if (node.stringValue().isBlank()) {
      problem(path, "must not be blank");
      return Optional.empty();
    }
    return Optional.of(node.stringValue());
  }

  Optional<JsonNode> array(final JsonNode node, final String path, final boolean required) {
    if (node == null || node.isNull()) {
      if (required) {
        problem(path, "missing");
      }
      return Optional.empty();
    }
    if (!node.isArray()) {
      problem(path, "must be an array");
      return Optional.empty();
    }
    return Optional.of(node);
  }

  Optional<JsonNode> object(final JsonNode node, final String path) {
    if (!node.isObject()) {
      problem(path, "must be an object");
      return Optional.empty();
    }
    return Optional.of(node);
  }
}
