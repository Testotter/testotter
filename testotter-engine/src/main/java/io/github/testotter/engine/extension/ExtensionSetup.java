package io.github.testotter.engine.extension;

import io.github.testotter.spi.TestotterExtension;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * What the engine supplies to the registry (LLD §24.1).
 *
 * @param spiVersion the engine's {@code testotter-spi} version, such as {@code 1.0}
 * @param builtIns built-in extensions the engine constructs itself, such as the report sinks
 * @param mandatory IDs of built-in extensions that cannot be disabled: the {@code default} context
 *     policy and the language adapter's guardrail rules
 * @param sources the class loaders to discover extensions in, built-in sources first
 */
public record ExtensionSetup(
    String spiVersion,
    List<TestotterExtension> builtIns,
    Set<String> mandatory,
    List<ExtensionSource> sources) {

  /** Copies the lists. */
  public ExtensionSetup {
    Objects.requireNonNull(spiVersion, "spiVersion");
    builtIns = List.copyOf(builtIns);
    mandatory = Set.copyOf(mandatory);
    sources = List.copyOf(sources);
  }
}
