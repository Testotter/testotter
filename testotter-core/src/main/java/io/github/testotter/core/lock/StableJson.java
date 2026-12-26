package io.github.testotter.core.lock;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import tools.jackson.core.util.DefaultIndenter;
import tools.jackson.core.util.DefaultPrettyPrinter;
import tools.jackson.core.util.Separators;
import tools.jackson.core.util.Separators.Spacing;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * The committed JSON format of lock and baseline files (LLD §11): keys sorted, 2-space indent,
 * {@code "key": value}, arrays on one line ({@code [2, 3]}), {@code \n} line breaks on every OS and
 * a trailing newline.
 */
final class StableJson {

  static final JsonMapper MAPPER =
      JsonMapper.builder()
          .defaultPrettyPrinter(
              new DefaultPrettyPrinter(
                      Separators.createDefaultInstance()
                          .withObjectNameValueSpacing(Spacing.AFTER)
                          .withArrayElementSpacing(Spacing.AFTER)
                          .withObjectEmptySeparator("")
                          .withArrayEmptySeparator(""))
                  .withObjectIndenter(new DefaultIndenter("  ", "\n"))
                  .withArrayIndenter(DefaultPrettyPrinter.NopIndenter.instance()))
          .build();

  private StableJson() {}

  /** Renders a tree with sorted keys and a trailing newline. */
  static String write(final ObjectNode root) {
    return MAPPER.writerWithDefaultPrettyPrinter().writeValueAsString(sorted(root)) + "\n";
  }

  private static JsonNode sorted(final JsonNode node) {
    if (node instanceof ObjectNode object) {
      final ObjectNode copy = MAPPER.createObjectNode();
      final List<Map.Entry<String, JsonNode>> entries = new ArrayList<>(object.properties());
      entries.sort(Map.Entry.comparingByKey());
      entries.forEach(entry -> copy.set(entry.getKey(), sorted(entry.getValue())));
      return copy;
    }
    if (node instanceof ArrayNode array) {
      final ArrayNode copy = MAPPER.createArrayNode();
      array.forEach(item -> copy.add(sorted(item)));
      return copy;
    }
    return node;
  }
}
