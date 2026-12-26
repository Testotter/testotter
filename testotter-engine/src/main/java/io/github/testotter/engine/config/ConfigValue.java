package io.github.testotter.engine.config;

import java.util.Objects;

/**
 * An effective value and its source (LLD §26.2).
 *
 * @param value the typed value: {@code String}, {@code Long}, {@code BigDecimal}, {@code Double},
 *     {@code Boolean}, {@code List<String>} or {@code Map<String, String>}
 * @param source where it comes from
 */
public record ConfigValue(Object value, ConfigSource source) {

  /** Rejects missing components. */
  public ConfigValue {
    Objects.requireNonNull(value, "value");
    Objects.requireNonNull(source, "source");
  }

  /**
   * Renders the value as {@code testotter config} prints it.
   *
   * @return the text
   */
  public String text() {
    return ConfigValues.render(value);
  }
}
