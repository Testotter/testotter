package io.github.testotter.engine.config;

import io.github.testotter.spi.policy.EffectiveConfigView;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The resolved configuration: every value with its source (LLD §26.2). Keys without a default
 * appear only when set.
 *
 * @param values the values by dotted key, in key order
 */
public record EffectiveConfig(Map<String, ConfigValue> values) {

  /** Copies the values in key order. */
  public EffectiveConfig {
    values = Collections.unmodifiableMap(new TreeMap<>(values));
  }

  /**
   * Returns one value.
   *
   * @param key the dotted key
   * @return the value and its source, or empty if not set
   */
  public Optional<ConfigValue> get(final String key) {
    return Optional.ofNullable(values.get(key));
  }

  /**
   * Renders the configuration as {@code testotter config} prints it: one {@code key = value #
   * source} line per key, in key order, each ending with {@code \n}.
   *
   * @return the text
   */
  public String render() {
    final List<String> lines = new ArrayList<>();
    values.forEach(
        (key, value) -> lines.add("%s = %s  # %s\n".formatted(key, value.text(), value.source())));
    return String.join("", lines);
  }

  /**
   * Flattens the configuration for policy enforcers and the generation pipeline (LLD §26.3, §28):
   * lists are comma-separated, with {@code \} and {@code ,} inside an element escaped by {@code \}
   * ({@code EffectiveConfigView.list} reads them back), and every setting becomes its own {@code
   * <key>.<name>} entry.
   *
   * @return the view
   */
  public EffectiveConfigView view() {
    final Map<String, String> flat = new TreeMap<>();
    values.forEach((key, value) -> flatten(flat, key, value.value()));
    return new EffectiveConfigView(flat);
  }

  private static void flatten(
      final Map<String, String> flat, final String key, final Object value) {
    switch (value) {
      case Map<?, ?> settings ->
          settings.forEach((name, setting) -> flat.put(key + "." + name, String.valueOf(setting)));
      case List<?> list ->
          flat.put(
              key,
              String.join(
                  ",", list.stream().map(String::valueOf).map(EffectiveConfig::escape).toList()));
      default -> flat.put(key, ConfigValues.render(value));
    }
  }

  /** Escapes {@code \} and {@code ,} in a list element with {@code \}. */
  private static String escape(final String element) {
    return element.replace("\\", "\\\\").replace(",", "\\,");
  }
}
