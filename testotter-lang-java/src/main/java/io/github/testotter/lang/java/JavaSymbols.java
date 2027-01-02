package io.github.testotter.lang.java;

import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SymbolLookup;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Symbol lookup over the main sources and the compile class path (directories and JARs). Not
 * thread-safe.
 */
final class JavaSymbols implements SymbolLookup {

  private final ProjectLayout layout;
  private final Map<Path, Set<String>> jarEntries = new HashMap<>();
  private SupportCode support;

  JavaSymbols(final ProjectLayout layout) {
    this.layout = layout;
  }

  @Override
  public boolean classExists(final String className) {
    return JavaSources.find(layout.mainSources(), className).isPresent()
        || binaryNames(className).stream().anyMatch(this::onClassPath);
  }

  /** A driver exists if a support type carries {@code @TestotterDriver(name)} (LLD §10.2). */
  @Override
  public boolean driverExists(final String name) {
    return support().driver(name).isPresent();
  }

  /** A probe exists if a support type carries {@code @TestotterProbe(name)} (LLD §10.2). */
  @Override
  public boolean probeExists(final String name) {
    return support().probe(name).isPresent();
  }

  /** A fixtures class exists if a support type carries {@code @TestotterFixtures(name)}. */
  @Override
  public boolean fixturesExists(final String name) {
    return support().fixtures(name).isPresent();
  }

  private SupportCode support() {
    if (support == null) {
      support = SupportCode.scan(layout);
    }
    return support;
  }

  /** {@code a.b.Outer.Inner} → {@code a/b/Outer/Inner.class}, {@code a/b/Outer$Inner.class}, … */
  private static List<String> binaryNames(final String className) {
    final List<String> parts = Arrays.asList(className.split("\\.", -1));
    return java.util.stream.IntStream.range(0, parts.size())
        .mapToObj(split ->
            String.join("/", parts.subList(0, split + 1))
                + parts.subList(split + 1, parts.size()).stream()
                    .map(name -> "$" + name)
                    .collect(Collectors.joining())
                + ".class")
        .toList();
  }

  private boolean onClassPath(final String entry) {
    for (final Path element : layout.compileClasspath()) {
      if (Files.isDirectory(element)
          ? Files.isRegularFile(element.resolve(entry))
          : entries(element).contains(entry)) {
        return true;
      }
    }
    return false;
  }

  private Set<String> entries(final Path jar) {
    return jarEntries.computeIfAbsent(jar, JavaSymbols::readEntries);
  }

  private static Set<String> readEntries(final Path jar) {
    if (!Files.isRegularFile(jar)) {
      return Set.of();
    }
    try (ZipFile zip = new ZipFile(jar.toFile())) {
      return zip.stream().map(ZipEntry::getName).collect(Collectors.toUnmodifiableSet());
    } catch (IOException e) {
      throw JavaErrors.unparseableSource(JavaSources.slashes(jar), e.getMessage(), e);
    }
  }
}
