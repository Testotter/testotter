package io.github.testotter.engine.config;

import java.math.BigDecimal;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The typed, immutable configuration (LLD §26.1), built from an {@link EffectiveConfig}.
 *
 * @param specs the spec roots
 * @param language the language adapter ID
 * @param layout the source layout
 * @param steering the steering packs and directories
 * @param agent the agent adapters and budget
 * @param generate the generation settings
 * @param verify the verification settings
 * @param coverage the coverage thresholds and formats
 * @param extensions the extension selection and settings
 * @param effective every value with its source
 */
public record TestotterConfig(
    List<String> specs,
    String language,
    Layout layout,
    Steering steering,
    Agent agent,
    Generate generate,
    Verify verify,
    Coverage coverage,
    Extensions extensions,
    EffectiveConfig effective) {

  /** Copies the specs and rejects missing sections. */
  public TestotterConfig {
    specs = List.copyOf(specs);
    Objects.requireNonNull(language, "language");
    Objects.requireNonNull(layout, "layout");
    Objects.requireNonNull(steering, "steering");
    Objects.requireNonNull(agent, "agent");
    Objects.requireNonNull(generate, "generate");
    Objects.requireNonNull(verify, "verify");
    Objects.requireNonNull(coverage, "coverage");
    Objects.requireNonNull(extensions, "extensions");
    Objects.requireNonNull(effective, "effective");
  }

  /**
   * Source directories, relative to the project root.
   *
   * @param mainSources the production sources
   * @param supportSources the test support sources
   * @param unitTests the managed unit tests
   * @param integrationTests the managed integration tests
   * @param handWrittenTests the hand-written tests
   */
  public record Layout(
      List<String> mainSources,
      List<String> supportSources,
      String unitTests,
      String integrationTests,
      List<String> handWrittenTests) {

    /** Copies the lists. */
    public Layout {
      mainSources = List.copyOf(mainSources);
      supportSources = List.copyOf(supportSources);
      Objects.requireNonNull(unitTests, "unitTests");
      Objects.requireNonNull(integrationTests, "integrationTests");
      handWrittenTests = List.copyOf(handWrittenTests);
    }
  }

  /**
   * Steering sources.
   *
   * @param packs the pack coordinates or JAR paths
   * @param dirs the project steering directories
   */
  public record Steering(List<String> packs, List<String> dirs) {

    /** Copies the lists. */
    public Steering {
      packs = List.copyOf(packs);
      dirs = List.copyOf(dirs);
    }
  }

  /**
   * One agent role.
   *
   * @param adapter the adapter ID, empty if none is configured
   * @param settings the adapter settings
   */
  public record AgentRole(Optional<String> adapter, Map<String, String> settings) {

    /** Copies the settings. */
    public AgentRole {
      Objects.requireNonNull(adapter, "adapter");
      settings = Map.copyOf(settings);
    }
  }

  /**
   * Agent limits per run.
   *
   * @param maxCostUsd the cost limit in US dollars
   * @param maxTokens the token limit
   * @param maxClauses the clause limit
   */
  public record Budget(BigDecimal maxCostUsd, long maxTokens, long maxClauses) {

    /** Rejects a missing cost. */
    public Budget {
      Objects.requireNonNull(maxCostUsd, "maxCostUsd");
    }
  }

  /**
   * The agents.
   *
   * @param generate the generating agent
   * @param review the reviewing agent
   * @param budget the limits per run
   * @param maxAttempts the attempts per clause
   */
  public record Agent(AgentRole generate, AgentRole review, Budget budget, long maxAttempts) {

    /** Rejects missing parts. */
    public Agent {
      Objects.requireNonNull(generate, "generate");
      Objects.requireNonNull(review, "review");
      Objects.requireNonNull(budget, "budget");
    }
  }

  /**
   * Generation settings.
   *
   * @param contextAllowlist the globs of files an agent may see
   * @param redact the redaction patterns
   * @param runIntegration whether generation runs integration tests
   * @param maxTimeoutSeconds the largest timeout a generated test may declare
   * @param integrationPackage the package of integration test classes without {@code testClass}
   */
  public record Generate(
      List<String> contextAllowlist,
      List<String> redact,
      boolean runIntegration,
      long maxTimeoutSeconds,
      Optional<String> integrationPackage) {

    /** Copies the lists. */
    public Generate {
      contextAllowlist = List.copyOf(contextAllowlist);
      redact = List.copyOf(redact);
      Objects.requireNonNull(integrationPackage, "integrationPackage");
    }
  }

  /** What verify does when the inputs of a locked test changed. */
  public enum InputsChanged {
    /** Report a warning. */
    WARN,
    /** Fail verification. */
    FAIL
  }

  /**
   * Orphan detection.
   *
   * @param baseline the baseline file
   * @param failOnNew whether new orphans fail verification
   * @param exclude the excluded test globs
   */
  public record Orphans(String baseline, boolean failOnNew, List<String> exclude) {

    /** Copies the list. */
    public Orphans {
      Objects.requireNonNull(baseline, "baseline");
      exclude = List.copyOf(exclude);
    }
  }

  /**
   * Verification settings.
   *
   * @param inputsChanged the reaction to changed inputs
   * @param orphans the orphan detection
   * @param pendingEnabled whether pending clauses are allowed
   */
  public record Verify(InputsChanged inputsChanged, Orphans orphans, boolean pendingEnabled) {

    /** Rejects missing parts. */
    public Verify {
      Objects.requireNonNull(inputsChanged, "inputsChanged");
      Objects.requireNonNull(orphans, "orphans");
    }
  }

  /**
   * Coverage thresholds and report formats.
   *
   * @param minPassing the smallest passing ratio
   * @param minStrong the smallest strong ratio
   * @param cobertura whether the Cobertura report is written
   * @param html whether the HTML report is written
   */
  public record Coverage(double minPassing, double minStrong, boolean cobertura, boolean html) {}

  /**
   * Extension selection and settings.
   *
   * @param enabled the extension IDs to enable
   * @param disabled the extension IDs to disable
   * @param settings the settings by extension ID
   */
  public record Extensions(
      List<String> enabled, List<String> disabled, Map<String, Map<String, String>> settings) {

    /** Copies the lists and settings. */
    public Extensions {
      enabled = List.copyOf(enabled);
      disabled = List.copyOf(disabled);
      settings = Map.copyOf(settings);
    }

    /**
     * Returns the IDs of the extensions whose failure stops the operation: those with {@code
     * extensions.<id>.settings.required: true} (LLD §23.6, §28.2).
     *
     * @return the IDs, sorted
     */
    public Set<String> required() {
      final Set<String> ids = new TreeSet<>();
      settings.forEach((id, values) -> {
        if ("true".equals(values.get("required"))) {
          ids.add(id);
        }
      });
      return Collections.unmodifiableSet(ids);
    }
  }

  /**
   * Builds the typed configuration.
   *
   * @param effective the resolved values; every key with a default must be present
   * @return the configuration
   */
  public static TestotterConfig from(final EffectiveConfig effective) {
    final Values values = new Values(effective);
    return new TestotterConfig(
        values.list("specs"),
        values.string("language"),
        new Layout(
            values.list("layout.mainSources"),
            values.list("layout.supportSources"),
            values.string("layout.managedTests.unit"),
            values.string("layout.managedTests.integration"),
            values.list("layout.handWrittenTests")),
        new Steering(values.list("steering.packs"), values.list("steering.dirs")),
        new Agent(
            values.role("agent.generate"),
            values.role("agent.review"),
            new Budget(
                (BigDecimal) values.value("agent.budget.maxCostUsd"),
                values.number("agent.budget.maxTokens"),
                values.number("agent.budget.maxClauses")),
            values.number("agent.maxAttempts")),
        new Generate(
            values.list("generate.contextAllowlist"),
            values.list("generate.redact"),
            values.flag("generate.runIntegration"),
            values.number("generate.maxTimeoutSeconds"),
            values.optional("generate.integrationPackage")),
        new Verify(
            InputsChanged.valueOf(values.string("verify.inputsChanged").toUpperCase(Locale.ROOT)),
            new Orphans(
                values.string("verify.orphans.baseline"),
                values.flag("verify.orphans.failOnNew"),
                values.list("verify.orphans.exclude")),
            values.flag("verify.pending.enabled")),
        new Coverage(
            (Double) values.value("coverage.minPassing"),
            (Double) values.value("coverage.minStrong"),
            values.flag("coverage.cobertura"),
            values.flag("coverage.html")),
        new Extensions(
            values.list("extensions.enabled"),
            values.list("extensions.disabled"),
            values.extensionSettings()),
        effective);
  }

  /** Typed access to the effective values. */
  private record Values(EffectiveConfig effective) {

    Object value(final String key) {
      return effective
          .get(key)
          .orElseThrow(() -> new IllegalArgumentException("missing configuration key " + key))
          .value();
    }

    String string(final String key) {
      return (String) value(key);
    }

    long number(final String key) {
      return (Long) value(key);
    }

    boolean flag(final String key) {
      return (Boolean) value(key);
    }

    @SuppressWarnings("unchecked") // ConfigValues stores every LIST value as List<String>.
    List<String> list(final String key) {
      return (List<String>) value(key);
    }

    @SuppressWarnings(
        "unchecked") // ConfigValues stores every SETTINGS value as Map<String, String>.
    Map<String, String> settings(final String key) {
      return (Map<String, String>) value(key);
    }

    Optional<String> optional(final String key) {
      return effective.get(key).map(value -> (String) value.value());
    }

    AgentRole role(final String prefix) {
      return new AgentRole(optional(prefix + ".adapter"), settings(prefix + ".settings"));
    }

    Map<String, Map<String, String>> extensionSettings() {
      final Map<String, Map<String, String>> settings = new TreeMap<>();
      for (final String key : effective.values().keySet()) {
        ConfigSchema.extensionId(key).ifPresent(id -> settings.put(id, settings(key)));
      }
      return settings;
    }
  }
}
