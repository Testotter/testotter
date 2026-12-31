package io.github.testotter.engine.extension;

import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.SpiVersionRange;
import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.policy.PolicyEnforcer;
import io.github.testotter.spi.report.ReportSink;
import io.github.testotter.spi.steering.SteeringSource;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The enabled, compatible and initialised extensions of a project, by SPI (LLD §24).
 *
 * <p>An extension found through a built-in source, or constructed by the engine, is enabled unless
 * listed in {@code extensions.disabled}; any other extension runs only if listed in {@code
 * extensions.enabled}. Extensions that do not run are never checked or initialised.
 */
public final class ExtensionRegistry {

  /** Every SPI the registry discovers. */
  public static final List<Class<? extends TestotterExtension>> SPIS =
      List.of(
          LanguageAdapter.class,
          AgentAdapterFactory.class,
          ContextPolicy.class,
          GuardrailRule.class,
          SteeringSource.class,
          ReportSink.class,
          CredentialProvider.class,
          PolicyEnforcer.class,
          AuditSink.class);

  private static final Comparator<TestotterExtension> ORDER =
      Comparator.comparingInt(TestotterExtension::order).thenComparing(TestotterExtension::id);

  private final Map<Class<?>, List<TestotterExtension>> active;

  private ExtensionRegistry(final Map<Class<?>, List<TestotterExtension>> active) {
    this.active = active;
  }

  /**
   * Discovers, selects, checks and initialises the extensions.
   *
   * @param config the {@code extensions} section of the configuration
   * @param setup what the engine supplies
   * @return the registry
   * @throws io.github.testotter.model.TestotterException {@code TOE-611} for an enablement that
   *     cannot be applied, {@code TOE-612} for a duplicate ID, {@code TOE-613} for an incompatible
   *     extension, {@code TOE-614} if an extension cannot be loaded or initialised
   */
  public static ExtensionRegistry load(
      final TestotterConfig.Extensions config, final ExtensionSetup setup) {
    checkConfig(config, setup.mandatory());
    final List<Candidate> candidates = Discovery.discover(SPIS, setup);
    checkEnabledExist(config, candidates);
    final Map<Class<?>, List<TestotterExtension>> active = new LinkedHashMap<>();
    for (final Class<? extends TestotterExtension> spi : SPIS) {
      active.put(spi, select(spi, candidates, config));
    }
    final Set<TestotterExtension> distinct = Collections.newSetFromMap(new IdentityHashMap<>());
    active.values().forEach(distinct::addAll);
    final List<TestotterExtension> ordered = new ArrayList<>(distinct);
    ordered.sort(ORDER);
    ordered.forEach(extension -> checkCompatible(extension, setup.spiVersion()));
    ordered.forEach(extension -> init(extension, config, setup.projectDir()));
    return new ExtensionRegistry(active);
  }

  /**
   * Returns the running extensions of one SPI, ordered by {@code order()}, then ID.
   *
   * @param spi the SPI, one of {@link #SPIS}
   * @param <T> the SPI type
   * @return the extensions
   */
  public <T extends TestotterExtension> List<T> extensions(final Class<T> spi) {
    final List<TestotterExtension> found = active.get(spi);
    if (found == null) {
      throw new IllegalArgumentException("not an extension SPI: " + spi.getName());
    }
    return found.stream().map(spi::cast).toList();
  }

  private static void checkConfig(
      final TestotterConfig.Extensions config, final Set<String> mandatory) {
    for (final String id : new TreeSet<>(config.disabled())) {
      if (config.enabled().contains(id)) {
        throw ExtensionErrors.enablement("extension " + id + " is both enabled and disabled");
      }
      if (mandatory.contains(id)) {
        throw ExtensionErrors.enablement("built-in extension " + id + " cannot be disabled");
      }
    }
  }

  private static void checkEnabledExist(
      final TestotterConfig.Extensions config, final List<Candidate> candidates) {
    final Set<String> found = new TreeSet<>();
    candidates.forEach(candidate -> found.add(candidate.extension().id()));
    for (final String id : new TreeSet<>(config.enabled())) {
      if (!found.contains(id)) {
        throw ExtensionErrors.enablement(
            "enabled extension " + id + " is not on the extension class path");
      }
    }
  }

  private static List<TestotterExtension> select(
      final Class<?> spi,
      final List<Candidate> candidates,
      final TestotterConfig.Extensions config) {
    final Map<String, TestotterExtension> byId = new LinkedHashMap<>();
    for (final Candidate candidate : candidates) {
      final TestotterExtension extension = candidate.extension();
      final String id = extension.id();
      final boolean runs =
          !config.disabled().contains(id) && (candidate.builtIn() || config.enabled().contains(id));
      if (!candidate.spi().equals(spi) || !runs) {
        continue;
      }
      final TestotterExtension other = byId.putIfAbsent(id, extension);
      if (other != null) {
        throw ExtensionErrors.duplicate(
            "two %s extensions have the ID %s: %s and %s"
                .formatted(
                    spi.getSimpleName(),
                    id,
                    other.getClass().getName(),
                    extension.getClass().getName()));
      }
    }
    final List<TestotterExtension> selected = new ArrayList<>(byId.values());
    selected.sort(ORDER);
    return List.copyOf(selected);
  }

  private static void checkCompatible(final TestotterExtension extension, final String spiVersion) {
    final String range = extension.spiRange();
    final SpiVersionRange parsed;
    try {
      parsed = SpiVersionRange.parse(range);
    } catch (IllegalArgumentException e) {
      throw ExtensionErrors.incompatible(
          "extension %s declares an invalid spiRange: %s".formatted(extension.id(), e.getMessage()),
          e);
    }
    if (!parsed.contains(spiVersion)) {
      throw ExtensionErrors.incompatible(
          "extension %s supports testotter-spi %s, but this is testotter-spi %s"
              .formatted(extension.id(), range, spiVersion),
          null);
    }
  }

  // An extension's init may throw anything; it is reported with the extension's ID.
  @SuppressWarnings("PMD.AvoidCatchingGenericException")
  private static void init(
      final TestotterExtension extension,
      final TestotterConfig.Extensions config,
      final Optional<Path> projectDir) {
    final String id = extension.id();
    try {
      extension.init(
          new ExtensionContext(id, config.settings().getOrDefault(id, Map.of()), projectDir));
    } catch (RuntimeException e) {
      throw ExtensionErrors.failed(
          "extension %s failed to initialise: %s".formatted(id, e.getMessage()), e);
    }
  }
}
