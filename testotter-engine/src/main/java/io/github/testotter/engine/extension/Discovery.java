package io.github.testotter.engine.extension;

import io.github.testotter.spi.TestotterExtension;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;

/**
 * Finds the candidates of every SPI (LLD §24.1): the engine's own built-ins, then every source in
 * order. A provider class found through several class loaders, for example a parent and its child,
 * is taken once, from the first source.
 */
final class Discovery {

  private Discovery() {}

  static List<Candidate> discover(
      final List<Class<? extends TestotterExtension>> spis, final ExtensionSetup setup) {
    final List<Candidate> candidates = new ArrayList<>();
    for (final Class<? extends TestotterExtension> spi : spis) {
      final Set<Class<?>> seen = new HashSet<>();
      for (final TestotterExtension extension : setup.builtIns()) {
        if (spi.isInstance(extension) && seen.add(extension.getClass())) {
          candidates.add(new Candidate(spi, extension, true));
        }
      }
      for (final ExtensionSource source : setup.sources()) {
        load(spi, source, seen, candidates);
      }
    }
    return List.copyOf(candidates);
  }

  private static void load(
      final Class<? extends TestotterExtension> spi,
      final ExtensionSource source,
      final Set<Class<?>> seen,
      final List<Candidate> candidates) {
    try {
      for (final ServiceLoader.Provider<? extends TestotterExtension> provider :
          ServiceLoader.load(spi, source.loader()).stream().toList()) {
        if (seen.add(provider.type())) {
          candidates.add(new Candidate(spi, provider.get(), source.builtIn()));
        }
      }
    } catch (ServiceConfigurationError e) {
      throw ExtensionErrors.failed(
          "cannot load %s extensions: %s".formatted(spi.getSimpleName(), e.getMessage()), e);
    }
  }
}
