package io.github.testotter.engine.config;

import java.util.Collections;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;

/**
 * Values a front end sets on top of the file (LLD §26.2), such as Gradle DSL properties or CLI
 * options. A value is a {@code List} for list keys, a {@code Map} for settings keys, and for every
 * other key its text or a matching number or boolean.
 *
 * @param frontEnd the front end, such as {@code gradle} or {@code cli}; the source of every value
 * @param values the values by dotted key
 */
public record ConfigOverrides(String frontEnd, Map<String, Object> values) {

  /** Copies the values in key order. */
  public ConfigOverrides {
    Objects.requireNonNull(frontEnd, "frontEnd");
    values = Collections.unmodifiableMap(new TreeMap<>(values));
  }

  /**
   * No overrides.
   *
   * @param frontEnd the front end
   * @return empty overrides
   */
  public static ConfigOverrides none(final String frontEnd) {
    return new ConfigOverrides(frontEnd, Map.of());
  }
}
