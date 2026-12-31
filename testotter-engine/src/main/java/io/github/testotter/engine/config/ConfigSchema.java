package io.github.testotter.engine.config;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;

/** The keys of {@code testotter.yaml} format 1 with their types and defaults (LLD §26.1). */
final class ConfigSchema {

  /** The format version key. */
  static final String FORMAT = "testotter";

  /** The only supported format version. */
  static final long FORMAT_VERSION = 1;

  /** Mappings that hold further keys. */
  static final Set<String> SECTIONS =
      Set.of(
          "layout",
          "layout.managedTests",
          "steering",
          "agent",
          "agent.generate",
          "agent.review",
          "agent.budget",
          "generate",
          "verify",
          "verify.orphans",
          "verify.pending",
          "coverage",
          "extensions");

  private static final Pattern EXTENSION_ID = Pattern.compile("[a-z][a-z0-9]*+(?:-[a-z0-9]++)*+");

  private static final Map<String, ConfigKey> KEYS = keys();

  private ConfigSchema() {}

  private static Map<String, ConfigKey> keys() {
    final Map<String, ConfigKey> keys = new LinkedHashMap<>();
    for (final ConfigKey key :
        List.of(
            ConfigKey.atLeast(FORMAT, ValueType.INTEGER, FORMAT_VERSION, 1),
            ConfigKey.of("specs", ValueType.LIST, List.of("specs")),
            ConfigKey.of("language", ValueType.STRING, "java"),
            ConfigKey.of("layout.mainSources", ValueType.LIST, List.of("src/main/java")),
            ConfigKey.of(
                "layout.supportSources", ValueType.LIST, List.of("src/testotterSupport/java")),
            ConfigKey.of("layout.managedTests.unit", ValueType.STRING, "src/testotterTest/java"),
            ConfigKey.of(
                "layout.managedTests.integration",
                ValueType.STRING,
                "src/testotterIntegrationTest/java"),
            ConfigKey.of("layout.handWrittenTests", ValueType.LIST, List.of("src/test/java")),
            ConfigKey.of("steering.packs", ValueType.LIST, List.of()),
            ConfigKey.of("steering.dirs", ValueType.LIST, List.of("testotter/steering")),
            ConfigKey.of("agent.generate.adapter", ValueType.STRING, null),
            ConfigKey.of("agent.generate.settings", ValueType.SETTINGS, Map.of()),
            ConfigKey.of("agent.review.adapter", ValueType.STRING, null),
            ConfigKey.of("agent.review.settings", ValueType.SETTINGS, Map.of()),
            ConfigKey.atLeast(
                "agent.budget.maxCostUsd", ValueType.DECIMAL, BigDecimal.valueOf(5), 0),
            ConfigKey.atLeast("agent.budget.maxTokens", ValueType.INTEGER, 2_000_000L, 1),
            ConfigKey.atLeast("agent.budget.maxClauses", ValueType.INTEGER, 200L, 1),
            ConfigKey.atLeast("agent.maxAttempts", ValueType.INTEGER, 3L, 1),
            ConfigKey.of(
                "generate.contextAllowlist",
                ValueType.LIST,
                List.of("src/main/java/**", "src/testotterSupport/java/**")),
            ConfigKey.of("generate.redact", ValueType.LIST, List.of()),
            ConfigKey.of("generate.runIntegration", ValueType.BOOLEAN, false),
            ConfigKey.atLeast("generate.maxTimeoutSeconds", ValueType.INTEGER, 30L, 1),
            ConfigKey.of("generate.integrationPackage", ValueType.PACKAGE, null),
            ConfigKey.choice("verify.inputsChanged", "warn", "warn", "fail"),
            ConfigKey.of("verify.orphans.baseline", ValueType.STRING, "testotter/baseline.json"),
            ConfigKey.of("verify.orphans.failOnNew", ValueType.BOOLEAN, true),
            ConfigKey.of("verify.orphans.exclude", ValueType.LIST, List.of()),
            ConfigKey.of("verify.pending.enabled", ValueType.BOOLEAN, false),
            ConfigKey.of("coverage.minPassing", ValueType.RATIO, 0.0),
            ConfigKey.of("coverage.minStrong", ValueType.RATIO, 0.0),
            ConfigKey.of("coverage.cobertura", ValueType.BOOLEAN, true),
            ConfigKey.of("coverage.html", ValueType.BOOLEAN, true),
            ConfigKey.of("extensions.enabled", ValueType.LIST, List.of()),
            ConfigKey.of("extensions.disabled", ValueType.LIST, List.of()))) {
      keys.put(key.name(), key);
    }
    return Collections.unmodifiableMap(keys);
  }

  /** Every fixed key, in schema order. */
  static Map<String, ConfigKey> fixedKeys() {
    return KEYS;
  }

  /**
   * Finds a key: a fixed key, or {@code extensions.<id>.settings} for a kebab-case ID.
   *
   * @param name the dotted key
   * @return the key, or empty if the schema has no such key
   */
  static Optional<ConfigKey> key(final String name) {
    final ConfigKey fixed = KEYS.get(name);
    if (fixed != null) {
      return Optional.of(fixed);
    }
    return extensionId(name).map(id -> ConfigKey.of(name, ValueType.SETTINGS, Map.of()));
  }

  /** The ID of an {@code extensions.<id>.settings} key. */
  static Optional<String> extensionId(final String name) {
    final String prefix = "extensions.";
    final String suffix = ".settings";
    if (!name.startsWith(prefix) || !name.endsWith(suffix)) {
      return Optional.empty();
    }
    final String id = name.substring(prefix.length(), name.length() - suffix.length());
    final boolean valid =
        EXTENSION_ID.matcher(id).matches() && !"enabled".equals(id) && !"disabled".equals(id);
    return valid ? Optional.of(id) : Optional.empty();
  }

  /** Whether a key is a section, including {@code extensions.<id>}. */
  static boolean isSection(final String name) {
    return SECTIONS.contains(name)
        || (name.startsWith("extensions.") && extensionId(name + ".settings").isPresent());
  }
}
