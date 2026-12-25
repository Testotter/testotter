package io.github.testotter.core.spec;

import io.github.testotter.core.spec.FrontMatterError.Kind;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;

/** Typed access to the values of a YAML mapping; type errors go to the collector. */
final class YamlValues {

  private static final Pattern DECIMAL = Pattern.compile("[-+]?\\d{1,9}");

  private final Map<String, Node> values;
  private final Map<String, Integer> keyLines;
  private final ErrorCollector errors;

  YamlValues(
      final Map<String, Node> values,
      final Map<String, Integer> keyLines,
      final ErrorCollector errors) {
    this.values = values;
    this.keyLines = keyLines;
    this.errors = errors;
  }

  /** A value that is absent or YAML null counts as missing. */
  Optional<Node> optional(final String key) {
    return Optional.ofNullable(values.get(key)).filter(node -> !Tag.NULL.equals(node.getTag()));
  }

  Optional<Node> required(final String key, final int lineIfAbsent) {
    final Optional<Node> node = optional(key);
    if (node.isEmpty()) {
      errors.add(
          Kind.MISSING_KEY,
          key,
          keyLines.getOrDefault(key, lineIfAbsent),
          "missing key '" + key + "'");
    }
    return node;
  }

  Optional<String> string(final String key) {
    return optional(key).flatMap(node -> scalar(key, node, "a string"));
  }

  boolean bool(final String key) {
    final Optional<Node> node = optional(key);
    if (node.isEmpty()) {
      return false;
    }
    if (node.get() instanceof ScalarNode scalar && Tag.BOOL.equals(scalar.getTag())) {
      return Boolean.parseBoolean(scalar.getValue().toLowerCase(Locale.ROOT));
    }
    errors.add(Kind.WRONG_TYPE, key, node.get(), "'" + key + "' must be true or false");
    return false;
  }

  List<String> strings(final String key) {
    final Optional<Node> node = optional(key);
    if (node.isEmpty()) {
      return List.of();
    }
    if (node.get() instanceof SequenceNode sequence
        && sequence.getValue().stream().allMatch(YamlValues::isString)) {
      return sequence.getValue().stream().map(item -> ((ScalarNode) item).getValue()).toList();
    }
    errors.add(Kind.WRONG_TYPE, key, node.get(), "'" + key + "' must be a list of strings");
    return List.of();
  }

  Optional<Integer> integer(final String key, final Node node) {
    if (node instanceof ScalarNode scalar
        && Tag.INT.equals(scalar.getTag())
        && DECIMAL.matcher(scalar.getValue()).matches()) {
      return Optional.of(Integer.parseInt(scalar.getValue()));
    }
    errors.add(Kind.WRONG_TYPE, key, node, "'" + key + "' must be a decimal integer");
    return Optional.empty();
  }

  Optional<String> scalar(final String key, final Node node, final String expected) {
    if (isString(node)) {
      return Optional.of(((ScalarNode) node).getValue());
    }
    errors.add(Kind.WRONG_TYPE, key, node, "'" + key + "' must be " + expected);
    return Optional.empty();
  }

  private static boolean isString(final Node node) {
    return node instanceof ScalarNode && !Tag.NULL.equals(node.getTag());
  }
}
