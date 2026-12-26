package io.github.testotter.engine.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/**
 * Loads the configuration: built-in defaults, then {@code testotter.yaml}, then front-end overrides
 * (LLD §26.2). Policy checks (step 4) run in the engine.
 */
public final class ConfigLoader {

  /** The default configuration file, at the project root. */
  public static final String DEFAULT_FILE = "testotter.yaml";

  private ConfigLoader() {}

  /**
   * Loads the configuration of a project.
   *
   * @param projectDir the project root
   * @param configFile an explicit file ({@code --config}, {@code configFile}), relative to the
   *     project root or absolute; empty for {@code testotter.yaml}, which may be absent
   * @param overrides the front-end overrides
   * @return the typed configuration
   * @throws io.github.testotter.model.TestotterException {@code TOE-601} for an invalid file,
   *     {@code TOE-602} for an invalid override, {@code TOE-603} if the file cannot be read
   */
  public static TestotterConfig load(
      final Path projectDir, final Optional<Path> configFile, final ConfigOverrides overrides) {
    final Path file = projectDir.resolve(configFile.orElse(Path.of(DEFAULT_FILE)));
    final Optional<String> yaml =
        configFile.isEmpty() && !Files.exists(file)
            ? Optional.empty()
            : Optional.of(read(projectDir, file));
    return resolve(
        yaml.map(text -> YamlConfigReader.read(text, name(projectDir, file))), overrides);
  }

  /**
   * Resolves a configuration document without touching the file system.
   *
   * @param yaml the document
   * @param file the file name used in sources and messages
   * @param overrides the front-end overrides
   * @return the typed configuration
   */
  public static TestotterConfig parse(
      final String yaml, final String file, final ConfigOverrides overrides) {
    return resolve(Optional.of(YamlConfigReader.read(yaml, file)), overrides);
  }

  private static TestotterConfig resolve(
      final Optional<Map<String, ConfigValue>> fileValues, final ConfigOverrides overrides) {
    final Map<String, ConfigValue> values = new TreeMap<>();
    ConfigSchema.fixedKeys()
        .forEach((name, key) ->
            key.defaultValue()
                .ifPresent(
                    value -> values.put(name, new ConfigValue(value, ConfigSource.DEFAULT))));
    fileValues.ifPresent(values::putAll);
    values.putAll(overrideValues(overrides));
    return TestotterConfig.from(new EffectiveConfig(values));
  }

  private static Map<String, ConfigValue> overrideValues(final ConfigOverrides overrides) {
    final ConfigSource source = new ConfigSource(ConfigSource.Kind.OVERRIDE, overrides.frontEnd());
    final Map<String, ConfigValue> values = new TreeMap<>();
    final List<String> problems = new ArrayList<>();
    overrides
        .values()
        .forEach((name, raw) -> {
          final Optional<ConfigKey> key = ConfigSchema.key(name);
          if (key.isEmpty() || ConfigSchema.FORMAT.equals(name)) {
            problems.add("unknown key " + name);
            return;
          }
          try {
            values.put(name, new ConfigValue(ConfigValues.fromOverride(key.get(), raw), source));
          } catch (IllegalArgumentException e) {
            problems.add(name + ": " + e.getMessage());
          }
        });
    if (!problems.isEmpty()) {
      throw ConfigErrors.invalidOverride(overrides.frontEnd(), problems);
    }
    return values;
  }

  private static String read(final Path projectDir, final Path file) {
    try {
      return Files.readString(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw ConfigErrors.unreadable(name(projectDir, file), e);
    }
  }

  private static String name(final Path projectDir, final Path file) {
    final Path shown =
        file.normalize().startsWith(projectDir.normalize())
            ? projectDir.normalize().relativize(file.normalize())
            : file;
    return shown.toString().replace('\\', '/');
  }
}
