package io.github.testotter.lang.java;

import static io.github.testotter.lang.java.CompileRunFixture.currentJunit;
import static io.github.testotter.lang.java.CompileRunFixture.generated;
import static io.github.testotter.lang.java.CompileRunFixture.layout;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestStatus;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The class loader of a run is closed afterwards, so no JAR or class file stays open (no file locks
 * on Windows, LLD §9.5). The open-file check reads {@code /proc/self/fd} where it exists (Linux);
 * deleting every file after the run checks the same on every platform, and fails on Windows while a
 * file is still open.
 */
class RunClassLoaderTest {

  private static final String TEST_ID = "com.acme.JarSpecTest#fromJar";

  @TempDir Path dir;

  @Test
  void theRunClassLoaderIsClosedAndNoFileStaysOpen() throws IOException {
    final ProjectLayout compileLayout = layout(dir, currentJunit());
    final JavaLanguageAdapter adapter = new JavaLanguageAdapter();
    assertThat(
            adapter
                .compile(
                    List.of(
                        generated(
                            "com.acme.JarSpecTest",
                            "package com.acme;",
                            "import org.junit.jupiter.api.Test;",
                            "class JarSpecTest {",
                            "  @Test void fromJar() {",
                            "    new Helper();",
                            "  }",
                            "  static class Helper {}",
                            "  static class Unused {}",
                            "}")),
                    compileLayout)
                .success())
        .isTrue();
    final Path jar = jar(compileLayout.outputDir(), dir.resolve("lib/tests.jar"));
    final List<Path> runtime = new ArrayList<>(currentJunit());
    runtime.add(jar);
    final ProjectLayout runLayout = layout(dir, List.of(), runtime);
    // Leaves an empty output directory: the test classes come from the JAR only.
    assertThat(adapter.compile(List.of(), runLayout).success()).isTrue();
    final List<URLClassLoader> loaders = new ArrayList<>();

    assertThat(
            new TestRunner(loaders::add)
                .run(List.of(TEST_ID), runLayout, Duration.ofSeconds(30))
                .outcomes())
        .singleElement()
        .satisfies(o -> assertThat(o.status()).isEqualTo(TestStatus.PASSED));

    assertThat(loaders).hasSize(1);
    assertThatThrownBy(() -> loaders.get(0).loadClass("com.acme.JarSpecTest$Unused"))
        .as("a closed URLClassLoader loads no class it has not loaded yet")
        .isInstanceOf(ClassNotFoundException.class);
    final Path real = dir.toRealPath();
    assertThat(openFiles()).noneMatch(p -> p.startsWith(real));
    Files.delete(jar);
    CompileFiles.recreate(dir);
    assertThat(dir).isEmptyDirectory();
  }

  /** Paths of the files this process holds open; empty without {@code /proc/self/fd}. */
  private static List<Path> openFiles() throws IOException {
    final Path fds = Path.of("/proc/self/fd");
    if (!Files.isDirectory(fds)) {
      return List.of();
    }
    final List<Path> open = new ArrayList<>();
    try (Stream<Path> links = Files.list(fds)) {
      for (final Path link : links.toList()) {
        try {
          open.add(Files.readSymbolicLink(link));
        } catch (IOException e) {
          // The descriptor was closed while listing.
        }
      }
    }
    return List.copyOf(open);
  }

  private static Path jar(final Path classes, final Path jar) throws IOException {
    Files.createDirectories(jar.getParent());
    try (OutputStream file = Files.newOutputStream(jar);
        JarOutputStream out = new JarOutputStream(file);
        Stream<Path> walk = Files.walk(classes)) {
      for (final Path path : walk.filter(Files::isRegularFile).sorted().toList()) {
        out.putNextEntry(new JarEntry(classes.relativize(path).toString().replace('\\', '/')));
        Files.copy(path, out);
        out.closeEntry();
      }
    }
    return jar;
  }
}
