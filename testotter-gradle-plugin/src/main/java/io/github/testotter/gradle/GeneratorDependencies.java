package io.github.testotter.gradle;

import io.github.testotter.engine.config.TestotterConfig;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * The dependencies of {@code testotterGenerator} (LLD §16.2): {@code testotter-generate}, the
 * built-in agent adapter that {@code agent.generate.adapter} names and {@code
 * testotter-credentials-aws}, all at the plugin's version. Another adapter ID adds no adapter: it
 * comes from {@code testotterExtensions}, or the engine reports it (TOE-904).
 */
final class GeneratorDependencies {

  /** The IDs of the built-in agent adapters, each in {@code testotter-agent-<id>}. */
  static final Set<String> BUILT_IN_ADAPTERS =
      Set.of("scripted", "anthropic", "bedrock", "claude-code");

  private GeneratorDependencies() {}

  /**
   * The coordinates for a configuration.
   *
   * @param config the configuration
   * @param version the plugin's Testotter version
   * @return the coordinates, {@code testotter-generate} first
   */
  static List<String> of(final TestotterConfig config, final String version) {
    return of(config.agent().generate().adapter(), version);
  }

  /**
   * The coordinates for an adapter ID.
   *
   * @param adapter the adapter ID, empty if none is configured
   * @param version the plugin's Testotter version
   * @return the coordinates, {@code testotter-generate} first
   */
  static List<String> of(final Optional<String> adapter, final String version) {
    final List<String> coordinates = new ArrayList<>();
    coordinates.add(coordinate("testotter-generate", version));
    adapter
        .filter(BUILT_IN_ADAPTERS::contains)
        .ifPresent(id -> coordinates.add(coordinate("testotter-agent-" + id, version)));
    coordinates.add(coordinate("testotter-credentials-aws", version));
    return List.copyOf(coordinates);
  }

  private static String coordinate(final String module, final String version) {
    return TestotterDependencies.GROUP + ":" + module + ":" + version;
  }
}
