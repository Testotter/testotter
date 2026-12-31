package io.github.testotter.engine.extension;

import io.github.testotter.spi.TestotterExtension;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What the engine supplies to the registry (LLD §24.1).
 *
 * @param spiVersion the engine's {@code testotter-spi} version, such as {@code 1.0}
 * @param builtIns built-in extensions the engine constructs itself, such as the report sinks
 * @param mandatory IDs of built-in extensions that cannot be disabled: the {@code default} context
 *     policy and the language adapter's guardrail rules
 * @param sources the class loaders to discover extensions in, built-in sources first
 * @param projectDir the project directory, passed to every extension in its {@code
 *     ExtensionContext}; empty when the engine works without a project
 */
public record ExtensionSetup(
    String spiVersion,
    List<TestotterExtension> builtIns,
    Set<String> mandatory,
    List<ExtensionSource> sources,
    Optional<Path> projectDir) {

  /** Copies the lists. */
  public ExtensionSetup {
    Objects.requireNonNull(spiVersion, "spiVersion");
    builtIns = List.copyOf(builtIns);
    mandatory = Set.copyOf(mandatory);
    sources = List.copyOf(sources);
    Objects.requireNonNull(projectDir, "projectDir");
  }

  /**
   * Creates a setup without a project directory.
   *
   * @param spiVersion the engine's {@code testotter-spi} version
   * @param builtIns built-in extensions the engine constructs itself
   * @param mandatory IDs of built-in extensions that cannot be disabled
   * @param sources the class loaders to discover extensions in, built-in sources first
   */
  public ExtensionSetup(
      final String spiVersion,
      final List<TestotterExtension> builtIns,
      final Set<String> mandatory,
      final List<ExtensionSource> sources) {
    this(spiVersion, builtIns, mandatory, sources, Optional.empty());
  }
}
