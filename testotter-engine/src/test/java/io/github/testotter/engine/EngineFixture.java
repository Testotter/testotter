package io.github.testotter.engine;

import io.github.testotter.engine.config.ConfigLoader;
import io.github.testotter.engine.config.ConfigOverrides;
import io.github.testotter.engine.extension.ExtensionSource;
import io.github.testotter.engine.extension.ServiceFiles;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;

/**
 * A copy of the {@code refunds} fixture project of the core pipeline tests (plan T4.4), and engines
 * over it with the real Java adapter.
 */
final class EngineFixture {

  /** The engine clock. */
  static final Instant NOW = Instant.parse("2027-01-10T09:00:00Z");

  final Path dir;
  final List<String> warnings = new ArrayList<>();

  EngineFixture(final Path tempDir) {
    this.dir = tempDir.resolve("refunds");
    TestResources.copy(TestResources.pipelineFixtures().resolve("projects/refunds"), dir);
  }

  /** An engine with the default configuration. */
  TestotterEngine engine() {
    return engine("testotter: 1\n");
  }

  /** An engine with a configuration and optional user extensions, all enabled by the YAML. */
  TestotterEngine engine(final String yaml, final Map<Class<?>, List<Class<?>>> extensions) {
    return engine(yaml, extensions, UnaryOperator.identity());
  }

  /** An engine whose environment is adjusted, for example with a generation service. */
  TestotterEngine engine(
      final String yaml,
      final Map<Class<?>, List<Class<?>>> extensions,
      final UnaryOperator<EngineEnvironment> adjust) {
    final List<ExtensionSource> sources = new ArrayList<>();
    sources.add(ExtensionSource.builtIn(Thread.currentThread().getContextClassLoader()));
    if (!extensions.isEmpty()) {
      sources.add(
          ExtensionSource.external(ServiceFiles.of(dir.resolveSibling("services"), extensions)));
    }
    return TestotterEngine.create(
        ConfigLoader.parse(yaml, ConfigLoader.DEFAULT_FILE, ConfigOverrides.none("test")),
        adjust.apply(
            EngineEnvironment.of(dir, sources)
                .withClock(Clock.fixed(NOW, ZoneOffset.UTC))
                .withWarnings(warnings::add)));
  }

  TestotterEngine engine(final String yaml) {
    return engine(yaml, Map.of());
  }

  String read(final String file) {
    try {
      return Files.readString(dir.resolve(file), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  void write(final String file, final String text) {
    try {
      Files.createDirectories(dir.resolve(file).getParent());
      Files.writeString(dir.resolve(file), text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Replaces text that must occur in the file. */
  void replace(final String file, final String target, final String replacement) {
    final String text = read(file);
    if (!text.contains(target)) {
      throw new IllegalArgumentException(target + " not in " + file);
    }
    write(file, text.replace(target, replacement));
  }

  boolean exists(final String file) {
    return Files.exists(dir.resolve(file));
  }
}
