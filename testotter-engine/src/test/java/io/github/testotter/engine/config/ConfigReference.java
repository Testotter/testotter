package io.github.testotter.engine.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Generates the key table of {@code docs/configuration.md} from {@link ConfigSchema}: the Key, Type
 * and Default columns from the schema, the Description column from the page (plan T10.7).
 */
final class ConfigReference {

  static final String START = "<!-- config-keys:start -->";
  static final String END = "<!-- config-keys:end -->";

  /** The settings of an extension, the one key the schema builds from the extension ID. */
  static final String EXTENSION_SETTINGS = "extensions.<id>.settings";

  private static final String HEADER =
      "| Key | Type | Default | Description |\n|---|---|---|---|\n";

  private static final Path PAGE =
      Path.of(System.getProperty("testotter.docsDir", "../docs"), "configuration.md");

  private ConfigReference() {}

  /** The page, with {@code \n} line breaks. */
  static String read() throws IOException {
    return Files.readString(PAGE, StandardCharsets.UTF_8).replace("\r\n", "\n");
  }

  /**
   * The page with its key table generated from the schema; written to the page when the system
   * property {@code testotter.updateDocs} is {@code true}.
   */
  static String expected() throws IOException {
    final String document = read();
    final String expected = document.replace(block(document), generated(descriptions(document)));
    if (Boolean.getBoolean("testotter.updateDocs") && !expected.equals(document)) {
      Files.writeString(PAGE, expected, StandardCharsets.UTF_8);
    }
    return expected;
  }

  /** The description of each key in the page's table, in table order. */
  static Map<String, String> descriptions(final String document) {
    final Map<String, String> descriptions = new LinkedHashMap<>();
    for (final String line : block(document).split("\n", -1)) {
      if (line.startsWith("| `") && line.endsWith(" |")) {
        final String[] cells = line.substring(2, line.length() - 2).split(" \\| ", 4);
        final String key = cells[0].substring(1, cells[0].length() - 1);
        descriptions.put(key, cells.length == 4 ? cells[3].strip() : "");
      }
    }
    return descriptions;
  }

  /** Every key of the schema, in schema order, then the extension settings. */
  static List<String> keyNames() {
    final List<String> names = new ArrayList<>(ConfigSchema.fixedKeys().keySet());
    names.add(EXTENSION_SETTINGS);
    return names;
  }

  private static String block(final String document) {
    final int start = document.indexOf(START);
    final int end = document.indexOf(END);
    assertThat(start).as("%s in configuration.md", START).isNotNegative();
    assertThat(end).as("%s after %s", END, START).isGreaterThan(start);
    return document.substring(start + START.length() + 1, end);
  }

  private static String generated(final Map<String, String> descriptions) {
    final StringBuilder table = new StringBuilder(HEADER);
    for (final ConfigKey key : ConfigSchema.fixedKeys().values()) {
      row(table, key.name(), type(key), defaultText(key), descriptions);
    }
    row(table, EXTENSION_SETTINGS, type(ValueType.SETTINGS), "`{}`", descriptions);
    return table.toString();
  }

  private static void row(
      final StringBuilder table,
      final String name,
      final String type,
      final String defaultText,
      final Map<String, String> descriptions) {
    table
        .append("| `")
        .append(name)
        .append("` | ")
        .append(type)
        .append(" | ")
        .append(defaultText)
        .append(" | ")
        .append(descriptions.getOrDefault(name, ""))
        .append(" |\n");
  }

  /** The Type column of a key. */
  static String type(final ConfigKey key) {
    return switch (key.type()) {
      case INTEGER -> "integer ≥ " + key.minimum();
      case DECIMAL -> "number ≥ " + key.minimum();
      case CHOICE ->
          key.choices().stream().map(c -> "`" + c + "`").collect(Collectors.joining(" or "));
      default -> type(key.type());
    };
  }

  private static String type(final ValueType type) {
    return switch (type) {
      case STRING -> "string";
      case RATIO -> "number from 0 to 1";
      case BOOLEAN -> "boolean";
      case PACKAGE -> "Java package name";
      case LIST -> "list of strings";
      case SETTINGS -> "map of strings";
      case INTEGER, DECIMAL, CHOICE -> throw new IllegalArgumentException(type.name());
    };
  }

  /** The Default column of a key. */
  static String defaultText(final ConfigKey key) {
    return key.defaultValue().map(value -> "`" + ConfigValues.render(value) + "`").orElse("none");
  }
}
