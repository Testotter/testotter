package io.github.testotter.engine.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Defaults, then the file, then front-end overrides, for every key (LLD §26.2). */
class ConfigPrecedenceTest {

  /** A file value and an override value of one key, each different from the default. */
  private record Sample(String yaml, Object fileValue, Object override, Object overrideValue) {}

  static Stream<String> keys() {
    return ConfigSchema.fixedKeys().keySet().stream()
        .filter(name -> !ConfigSchema.FORMAT.equals(name));
  }

  private static Sample sample(final ConfigKey key) {
    return switch (key.type()) {
      case STRING -> new Sample("file-value", "file-value", "cli-value", "cli-value");
      case INTEGER -> new Sample("7", 7L, "9", 9L);
      case DECIMAL -> new Sample("7.5", new BigDecimal("7.5"), 9, new BigDecimal("9"));
      case RATIO -> new Sample("0.5", 0.5, "0.75", 0.75);
      case BOOLEAN -> {
        final boolean flip = !(Boolean) key.defaultValue().orElseThrow();
        yield new Sample(String.valueOf(flip), flip, String.valueOf(!flip), !flip);
      }
      case CHOICE -> new Sample("fail", "fail", "warn", "warn");
      case PACKAGE -> new Sample("org.file", "org.file", "org.cli", "org.cli");
      case LIST ->
          new Sample("[file-a, file-b]", List.of("file-a", "file-b"), List.of(1), List.of("1"));
      case SETTINGS ->
          new Sample("{ k: file }", Map.of("k", "file"), Map.of("k", 2), Map.of("k", "2"));
    };
  }

  /** {@code a.b.c} with value {@code v} as {@code a: { b: { c: v } }}. */
  private static String yaml(final String name, final String value) {
    return "testotter: 1\n" + entry(name, value) + "\n";
  }

  private static String entry(final String name, final String value) {
    final int dot = name.indexOf('.');
    return dot < 0
        ? name + ": " + value
        : name.substring(0, dot) + ": { " + entry(name.substring(dot + 1), value) + " }";
  }

  static Stream<String> keysWithDefault() {
    return keys().filter(name -> ConfigSchema.key(name).orElseThrow().defaultValue().isPresent());
  }

  static Stream<String> keysWithoutDefault() {
    return keys().filter(name -> ConfigSchema.key(name).orElseThrow().defaultValue().isEmpty());
  }

  @ParameterizedTest
  @MethodSource("keysWithDefault")
  void defaultApplies(final String name) {
    final ConfigKey key = ConfigSchema.key(name).orElseThrow();

    assertThat(ConfigFixtures.parse("testotter: 1\n").effective().get(name).orElseThrow())
        .isEqualTo(new ConfigValue(key.defaultValue().orElseThrow(), ConfigSource.DEFAULT));
  }

  @ParameterizedTest
  @MethodSource("keysWithoutDefault")
  void keyWithoutDefaultIsUnset(final String name) {
    assertThat(ConfigFixtures.parse("testotter: 1\n").effective().get(name)).isEmpty();
  }

  @ParameterizedTest
  @MethodSource("keys")
  void fileWinsOverDefault(final String name) {
    final Sample sample = sample(ConfigSchema.key(name).orElseThrow());
    final EffectiveConfig config = ConfigFixtures.parse(yaml(name, sample.yaml())).effective();

    assertThat(config.get(name).orElseThrow())
        .isEqualTo(
            new ConfigValue(
                sample.fileValue(), new ConfigSource(ConfigSource.Kind.FILE, "testotter.yaml:2")));
  }

  @ParameterizedTest
  @MethodSource("keys")
  void overrideWinsOverFile(final String name) {
    final Sample sample = sample(ConfigSchema.key(name).orElseThrow());
    final EffectiveConfig config =
        ConfigLoader.parse(
                yaml(name, sample.yaml()),
                "testotter.yaml",
                new ConfigOverrides("gradle", Map.of(name, sample.override())))
            .effective();

    assertThat(config.get(name).orElseThrow())
        .isEqualTo(
            new ConfigValue(
                sample.overrideValue(), new ConfigSource(ConfigSource.Kind.OVERRIDE, "gradle")));
  }
}
