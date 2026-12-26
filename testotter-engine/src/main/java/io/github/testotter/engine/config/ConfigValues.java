package io.github.testotter.engine.config;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;

/**
 * Converts YAML nodes and front-end overrides to typed values and renders them (LLD §26). A
 * conversion failure is an {@link IllegalArgumentException} whose message says what was expected.
 */
final class ConfigValues {

  private static final Set<Tag> NUMBERS = Set.of(Tag.INT, Tag.FLOAT);

  private ConfigValues() {}

  /** Converts a YAML node. */
  static Object fromYaml(final ConfigKey key, final Node node) {
    return switch (key.type()) {
      case LIST -> list(node);
      case SETTINGS -> settings(node);
      default -> scalar(key, node);
    };
  }

  /** Converts an override: a list, a map, or a scalar given as text, number or boolean. */
  static Object fromOverride(final ConfigKey key, final Object raw) {
    return switch (key.type()) {
      case LIST -> {
        if (!(raw instanceof List<?> values)) {
          throw new IllegalArgumentException("expected a list of values");
        }
        yield values.stream().map(String::valueOf).toList();
      }
      case SETTINGS -> {
        if (!(raw instanceof Map<?, ?> values)) {
          throw new IllegalArgumentException("expected a map of values");
        }
        final Map<String, String> settings = new TreeMap<>();
        values.forEach((name, value) -> settings.put(String.valueOf(name), String.valueOf(value)));
        yield Collections.unmodifiableMap(settings);
      }
      default -> ConfigScalars.parse(key, String.valueOf(raw));
    };
  }

  /** Renders a value for {@code testotter config} and {@link EffectiveConfig#view()}. */
  static String render(final Object value) {
    return switch (value) {
      case List<?> list ->
          list.stream().map(String::valueOf).collect(Collectors.joining(", ", "[", "]"));
      case Map<?, ?> map ->
          map.entrySet().stream()
              .map(entry -> entry.getKey() + ": " + entry.getValue())
              .collect(Collectors.joining(", ", "{", "}"));
      case BigDecimal decimal -> decimal.toPlainString();
      default -> String.valueOf(value);
    };
  }

  private static Object scalar(final ConfigKey key, final Node node) {
    if (!(node instanceof ScalarNode scalar) || scalar.getTag().equals(Tag.NULL)) {
      throw new IllegalArgumentException("expected " + ConfigScalars.describe(key));
    }
    final Tag tag = scalar.getTag();
    final boolean tagged =
        switch (key.type()) {
          case INTEGER -> tag.equals(Tag.INT);
          case DECIMAL, RATIO -> NUMBERS.contains(tag);
          case BOOLEAN -> tag.equals(Tag.BOOL);
          default -> true;
        };
    if (!tagged) {
      throw new IllegalArgumentException("expected " + ConfigScalars.describe(key));
    }
    return ConfigScalars.parse(key, scalar.getValue());
  }

  private static List<String> list(final Node node) {
    if (!(node instanceof SequenceNode sequence)) {
      throw new IllegalArgumentException("expected a list of values");
    }
    final List<String> values = new ArrayList<>();
    for (final Node item : sequence.getValue()) {
      values.add(text(item, "expected a list of values"));
    }
    return List.copyOf(values);
  }

  private static Map<String, String> settings(final Node node) {
    if (!(node instanceof MappingNode mapping)) {
      throw new IllegalArgumentException("expected a map of values");
    }
    final Map<String, String> settings = new TreeMap<>();
    for (final NodeTuple tuple : mapping.getValue()) {
      settings.put(
          text(tuple.getKeyNode(), "expected a map of values"),
          text(tuple.getValueNode(), "expected a map of values"));
    }
    return Collections.unmodifiableMap(settings);
  }

  private static String text(final Node node, final String expected) {
    if (!(node instanceof ScalarNode scalar) || scalar.getTag().equals(Tag.NULL)) {
      throw new IllegalArgumentException(expected);
    }
    return scalar.getValue();
  }
}
