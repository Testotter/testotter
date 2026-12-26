package io.github.testotter.core.lock;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import tools.jackson.databind.JsonNode;

/** Typed, validating access to the fields of a lock or baseline JSON object. */
final class JsonFields {

  private final String file;
  private final JsonNode node;
  private final String path;

  JsonFields(final String file, final JsonNode node, final String path) {
    this.file = file;
    this.node = node;
    this.path = path;
  }

  JsonNode required(final String name) {
    final JsonNode value = node.get(name);
    if (value == null) {
      throw problem("missing field '" + where(name) + "'");
    }
    return value;
  }

  String string(final String name) {
    final JsonNode value = required(name);
    if (!value.isString()) {
      throw problem("'" + where(name) + "' must be a string");
    }
    return value.asString();
  }

  boolean bool(final String name) {
    final JsonNode value = required(name);
    if (!value.isBoolean()) {
      throw problem("'" + where(name) + "' must be true or false");
    }
    return value.asBoolean();
  }

  JsonFields object(final String name) {
    final JsonNode value = required(name);
    if (!value.isObject()) {
      throw problem("'" + where(name) + "' must be an object");
    }
    return new JsonFields(file, value, where(name));
  }

  <T> List<T> list(final String name, final Function<JsonNode, T> item, final String itemType) {
    final JsonNode value = required(name);
    if (!value.isArray()) {
      throw problem("'" + where(name) + "' must be an array");
    }
    final List<T> items = new ArrayList<>();
    for (final JsonNode element : value) {
      final T converted = item.apply(element);
      if (converted == null) {
        throw problem("'" + where(name) + "' entries must be " + itemType);
      }
      items.add(converted);
    }
    return items;
  }

  JsonNode node() {
    return node;
  }

  String where(final String name) {
    return path.isEmpty() ? name : path + "." + name;
  }

  RuntimeException problem(final String message) {
    return problem(message, null);
  }

  RuntimeException problem(final String message, final Throwable cause) {
    return LockErrors.malformed(file, message, cause);
  }
}
