package io.github.testotter.engine.extension;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;

/**
 * A class loader that loads classes from the test class path but lists only the given service
 * providers, so each test controls what {@link java.util.ServiceLoader} finds.
 */
public final class ServiceFiles extends ClassLoader {

  private static final String SERVICES = "META-INF/services/";

  private final Path root;

  private ServiceFiles(final Path root) {
    super(Thread.currentThread().getContextClassLoader());
    this.root = root;
  }

  /**
   * Creates a class loader listing only the given providers.
   *
   * @param dir a directory for the service files
   * @param providers the provider classes by SPI
   * @return the class loader
   */
  public static ClassLoader of(final Path dir, final Map<Class<?>, List<Class<?>>> providers) {
    try {
      Files.createDirectories(dir.resolve(SERVICES));
      for (final Map.Entry<Class<?>, List<Class<?>>> entry : providers.entrySet()) {
        final List<String> names = entry.getValue().stream().map(Class::getName).toList();
        Files.writeString(
            dir.resolve(SERVICES + entry.getKey().getName()),
            String.join("\n", names) + "\n",
            StandardCharsets.UTF_8);
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
    return new ServiceFiles(dir);
  }

  @Override
  public Enumeration<URL> getResources(final String name) throws IOException {
    if (!name.startsWith(SERVICES)) {
      return super.getResources(name);
    }
    final Path file = root.resolve(name);
    return Files.exists(file)
        ? Collections.enumeration(List.of(file.toUri().toURL()))
        : Collections.emptyEnumeration();
  }
}
