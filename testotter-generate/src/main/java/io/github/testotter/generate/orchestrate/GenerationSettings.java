package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.Budget;
import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.policy.EffectiveConfigView;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * The settings of a generation run, read from the effective configuration (LLD §26.1). A key that
 * the view does not hold has its documented default.
 *
 * @param specRoots {@code specs}
 * @param pendingEnabled {@code verify.pending.enabled}
 * @param adapter {@code agent.generate.adapter}, empty when no agent is configured
 * @param agentSettings {@code agent.generate.settings}, by name
 * @param budget {@code agent.budget}
 * @param maxAttempts {@code agent.maxAttempts}
 * @param maxTimeoutSeconds {@code generate.maxTimeoutSeconds}
 * @param runIntegration {@code generate.runIntegration}
 * @param integrationPackage {@code generate.integrationPackage}, if set
 */
public record GenerationSettings(
    List<String> specRoots,
    boolean pendingEnabled,
    Optional<String> adapter,
    Map<String, String> agentSettings,
    Budget budget,
    int maxAttempts,
    int maxTimeoutSeconds,
    boolean runIntegration,
    Optional<String> integrationPackage) {

  /** The deadline of one agent call, retries included (LLD §10.5). */
  public static final Duration AGENT_TIMEOUT = Duration.ofMinutes(10);

  /** The output token limit of one agent call, lowered to what the budget has left (§10.5). */
  public static final int MAX_OUTPUT_TOKENS = 32_000;

  private static final String SETTINGS = "agent.generate.settings.";

  /** Rejects missing components and copies the collections. */
  public GenerationSettings {
    specRoots = List.copyOf(specRoots);
    Objects.requireNonNull(adapter, "adapter");
    agentSettings = Map.copyOf(agentSettings);
    Objects.requireNonNull(budget, "budget");
    Objects.requireNonNull(integrationPackage, "integrationPackage");
  }

  /**
   * Reads the settings from the effective configuration.
   *
   * @param config the effective configuration view (LLD §26.3)
   * @return the settings
   * @throws io.github.testotter.model.TestotterException {@code TOE-901} if a value is not of its
   *     type
   */
  public static GenerationSettings of(final EffectiveConfigView config) {
    final Map<String, String> settings = new TreeMap<>();
    config
        .values()
        .forEach((key, value) -> {
          if (key.startsWith(SETTINGS)) {
            settings.put(key.substring(SETTINGS.length()), value);
          }
        });
    final List<String> roots = config.list("specs");
    return new GenerationSettings(
        roots.isEmpty() ? List.of("specs") : roots,
        bool(config, "verify.pending.enabled", false),
        config.get("agent.generate.adapter").filter(id -> !id.isBlank()),
        settings,
        new Budget(
            decimal(config, "agent.budget.maxCostUsd"),
            number(config, "agent.budget.maxTokens", 2_000_000L),
            (int) number(config, "agent.budget.maxClauses", 200L)),
        (int) number(config, "agent.maxAttempts", 3L),
        (int) number(config, "generate.maxTimeoutSeconds", 30L),
        bool(config, "generate.runIntegration", false),
        config.get("generate.integrationPackage").filter(name -> !name.isBlank()));
  }

  /**
   * Returns the settings that {@code planFile} names test classes with (LLD §9.1).
   *
   * @return the spec roots and {@code generate.integrationPackage}
   */
  public FilePlanSettings filePlans() {
    return new FilePlanSettings(specRoots, integrationPackage);
  }

  /**
   * Returns the configured model, the {@code model} setting of the adapter.
   *
   * @return the model, or the empty string
   */
  public String model() {
    return agentSettings.getOrDefault("model", "");
  }

  /**
   * Returns the per-test timeout of generated tests.
   *
   * @return {@code generate.maxTimeoutSeconds} as a duration
   */
  public Duration testTimeout() {
    return Duration.ofSeconds(maxTimeoutSeconds);
  }

  private static String text(
      final EffectiveConfigView config, final String key, final String fallback) {
    return config.get(key).orElse(fallback);
  }

  private static BigDecimal decimal(final EffectiveConfigView config, final String key) {
    final String value = text(config, key, "5");
    try {
      return new BigDecimal(value);
    } catch (NumberFormatException e) {
      throw GenerateErrors.invalidRequest(key + " is not a number: " + value, e);
    }
  }

  private static long number(
      final EffectiveConfigView config, final String key, final long fallback) {
    final String value = text(config, key, Long.toString(fallback));
    try {
      return Long.parseLong(value);
    } catch (NumberFormatException e) {
      throw GenerateErrors.invalidRequest(key + " is not a whole number: " + value, e);
    }
  }

  private static boolean bool(
      final EffectiveConfigView config, final String key, final boolean fallback) {
    return Boolean.parseBoolean(text(config, key, Boolean.toString(fallback)));
  }
}
