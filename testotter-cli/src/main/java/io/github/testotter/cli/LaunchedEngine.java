package io.github.testotter.cli;

import io.github.testotter.engine.TestotterEngine;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URLClassLoader;
import java.util.List;
import java.util.Objects;

/**
 * An engine and the class loaders of its {@code --extensions-dir} JARs, which are closed with it so
 * that no JAR stays open (on Windows an open JAR cannot be deleted or replaced).
 *
 * @param engine the engine
 * @param loaders the extension class loaders
 */
record LaunchedEngine(TestotterEngine engine, List<URLClassLoader> loaders)
    implements AutoCloseable {

  /** Copies the loaders. */
  LaunchedEngine {
    Objects.requireNonNull(engine, "engine");
    loaders = List.copyOf(loaders);
  }

  @Override
  public void close() {
    engine.close();
    close(loaders);
  }

  /** Closes extension class loaders, for example when the engine could not be created. */
  static void close(final List<URLClassLoader> loaders) {
    loaders.forEach(LaunchedEngine::closeLoader);
  }

  private static void closeLoader(final URLClassLoader loader) {
    try {
      loader.close();
    } catch (IOException e) {
      throw new UncheckedIOException("cannot close the extension class loader", e);
    }
  }
}
