package io.github.testotter.engine.config;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * One key of the schema (LLD §26.1).
 *
 * @param name the dotted key, such as {@code coverage.minPassing}
 * @param type the value type
 * @param defaultValue the built-in default, empty if the key has none
 * @param minimum the smallest allowed number, for {@code INTEGER} and {@code DECIMAL}
 * @param choices the allowed values of a {@code CHOICE}
 */
record ConfigKey(
    String name,
    ValueType type,
    Optional<Object> defaultValue,
    long minimum,
    List<String> choices) {

  ConfigKey {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(type, "type");
    Objects.requireNonNull(defaultValue, "defaultValue");
    choices = List.copyOf(choices);
  }

  static ConfigKey of(final String name, final ValueType type, final Object defaultValue) {
    return new ConfigKey(name, type, Optional.ofNullable(defaultValue), 0, List.of());
  }

  static ConfigKey atLeast(
      final String name, final ValueType type, final Object defaultValue, final long minimum) {
    return new ConfigKey(name, type, Optional.of(defaultValue), minimum, List.of());
  }

  static ConfigKey choice(final String name, final String defaultValue, final String... choices) {
    return new ConfigKey(name, ValueType.CHOICE, Optional.of(defaultValue), 0, List.of(choices));
  }
}
