package io.github.testotter.engine.config;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import org.snakeyaml.engine.v2.api.LoadSettings;
import org.snakeyaml.engine.v2.api.lowlevel.Compose;
import org.snakeyaml.engine.v2.exceptions.Mark;
import org.snakeyaml.engine.v2.exceptions.MarkedYamlEngineException;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.schema.CoreSchema;

/**
 * Reads {@code testotter.yaml} into values with their file line (LLD §26.1). Every problem is
 * collected; if there is any, {@link #read} throws {@code TOE-601} listing them as {@code
 * <file>:<line>: <message>}.
 */
final class YamlConfigReader {

  private final String file;
  private final List<String> problems = new ArrayList<>();
  private final Map<String, ConfigValue> values = new TreeMap<>();

  private YamlConfigReader(final String file) {
    this.file = file;
  }

  /**
   * Reads a configuration document.
   *
   * @param yaml the document
   * @param file the repo-relative file name used in sources and messages
   * @return the values set in the file, by dotted key
   */
  static Map<String, ConfigValue> read(final String yaml, final String file) {
    final YamlConfigReader reader = new YamlConfigReader(file);
    reader.readDocument(yaml);
    if (!reader.problems.isEmpty()) {
      throw ConfigErrors.invalidFile(file, reader.problems);
    }
    return Map.copyOf(reader.values);
  }

  private void readDocument(final String yaml) {
    final Optional<Node> root;
    try {
      final LoadSettings settings =
          LoadSettings.builder()
              .setSchema(new CoreSchema())
              // Composed, then reported with their line below.
              .setAllowNonScalarKeys(true)
              .build();
      root = new Compose(settings).composeString(yaml);
    } catch (MarkedYamlEngineException e) {
      final int line = e.getProblemMark().map(YamlConfigReader::line).orElse(1);
      problem(line, "invalid YAML: " + e.getProblem());
      return;
    }
    if (root.isEmpty() || !(root.get() instanceof MappingNode mapping)) {
      problem(
          1, "expected a mapping with " + ConfigSchema.FORMAT + ": " + ConfigSchema.FORMAT_VERSION);
      return;
    }
    readMapping(mapping, "");
    final ConfigValue format = values.get(ConfigSchema.FORMAT);
    if (format == null) {
      problem(1, "missing required key " + ConfigSchema.FORMAT + " (the format version)");
    } else if (!format.value().equals(ConfigSchema.FORMAT_VERSION)) {
      problem(
          lineOf(format),
          "unsupported format version %s; expected %d"
              .formatted(format.value(), ConfigSchema.FORMAT_VERSION));
    }
  }

  private void readMapping(final MappingNode mapping, final String prefix) {
    final Set<String> seen = new HashSet<>();
    for (final NodeTuple tuple : mapping.getValue()) {
      final Node keyNode = tuple.getKeyNode();
      if (!(keyNode instanceof ScalarNode scalar)) {
        problem(line(keyNode), "expected a key name");
        continue;
      }
      final String name = prefix.isEmpty() ? scalar.getValue() : prefix + "." + scalar.getValue();
      if (!seen.add(name)) {
        problem(line(keyNode), "duplicate key " + name);
        continue;
      }
      readEntry(name, line(keyNode), tuple.getValueNode());
    }
  }

  private void readEntry(final String name, final int line, final Node value) {
    if (ConfigSchema.isSection(name)) {
      if (value instanceof MappingNode section) {
        readMapping(section, name);
      } else {
        problem(line, name + ": expected a mapping");
      }
      return;
    }
    final Optional<ConfigKey> key = ConfigSchema.key(name);
    if (key.isEmpty()) {
      problem(line, "unknown key " + name);
      return;
    }
    try {
      final Object converted = ConfigValues.fromYaml(key.get(), value);
      values.put(
          name,
          new ConfigValue(converted, new ConfigSource(ConfigSource.Kind.FILE, file + ":" + line)));
    } catch (IllegalArgumentException e) {
      problem(line, name + ": " + e.getMessage());
    }
  }

  private void problem(final int line, final String message) {
    problems.add(file + ":" + line + ": " + message);
  }

  private int lineOf(final ConfigValue value) {
    final String location = value.source().location();
    return Integer.parseInt(location.substring(location.lastIndexOf(':') + 1));
  }

  private static int line(final Node node) {
    return node.getStartMark().map(YamlConfigReader::line).orElse(1);
  }

  private static int line(final Mark mark) {
    return mark.getLine() + 1;
  }
}
