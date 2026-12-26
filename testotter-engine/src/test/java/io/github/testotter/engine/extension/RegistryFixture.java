package io.github.testotter.engine.extension;

import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.audit.AuditSink;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Builds registries for the tests. */
final class RegistryFixture {

  /** The SPI version the tests run with. */
  static final String SPI_VERSION = "1.0";

  private RegistryFixture() {}

  static TestotterConfig.Extensions config(
      final List<String> enabled, final List<String> disabled) {
    return new TestotterConfig.Extensions(enabled, disabled, Map.of());
  }

  static ExtensionSource external(final Path dir, final Class<?>... providers) {
    return ExtensionSource.external(
        ServiceFiles.of(dir, Map.of(AuditSink.class, List.of(providers))));
  }

  static ExtensionSource builtIn(final Path dir, final Class<?>... providers) {
    return ExtensionSource.builtIn(
        ServiceFiles.of(dir, Map.of(AuditSink.class, List.of(providers))));
  }

  static ExtensionSetup setup(final ExtensionSource... sources) {
    return new ExtensionSetup(SPI_VERSION, List.of(), Set.of(), List.of(sources));
  }

  static ExtensionSetup setup(
      final List<TestotterExtension> builtIns, final Set<String> mandatory) {
    return new ExtensionSetup(SPI_VERSION, builtIns, mandatory, List.of());
  }

  static List<String> auditIds(final ExtensionRegistry registry) {
    return registry.extensions(AuditSink.class).stream().map(TestotterExtension::id).toList();
  }
}
