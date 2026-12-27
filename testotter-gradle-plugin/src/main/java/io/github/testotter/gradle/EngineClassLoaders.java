package io.github.testotter.gradle;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import org.gradle.api.file.FileCollection;

/**
 * The class loaders the engine discovers extensions in (LLD §28.1): the plugin's own class path,
 * which holds the built-in extensions such as the Java language adapter, and one loader over the
 * {@code testotterExtensions} JARs.
 */
final class EngineClassLoaders {

  private EngineClassLoaders() {}

  /**
   * The class loader of the plugin. Gradle does not make it the context class loader of a task
   * action, so the context class loader is not an option here.
   */
  @SuppressWarnings("PMD.UseProperClassLoader")
  static ClassLoader plugin() {
    return EngineClassLoaders.class.getClassLoader();
  }

  /** A class loader over extension JARs, below the plugin's; the caller closes it. */
  static URLClassLoader extensions(final FileCollection jars) {
    final URL[] urls = jars.getFiles().stream().map(EngineClassLoaders::url).toArray(URL[]::new);
    return new URLClassLoader(urls, plugin());
  }

  private static URL url(final File file) {
    try {
      return file.toURI().toURL();
    } catch (MalformedURLException e) {
      throw new IllegalArgumentException(file.toString(), e);
    }
  }
}
