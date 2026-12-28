package io.github.testotter.lang.java;

import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.File;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/** Layouts and sources for the compile-and-run tests (LLD §9.5). */
final class CompileRunFixture {

  static final String MANAGED = "src/testotterTest/java/";
  static final String SUPPORT = "src/testotterSupport/java";

  private CompileRunFixture() {}

  /** JUnit Jupiter, Platform and launcher jars of the current release (from the build). */
  static List<Path> currentJunit() {
    return classpath("testotter.junit.current");
  }

  /** The same for the oldest supported release, JUnit 5.10 (LLD O3). */
  static List<Path> oldestJunit() {
    return classpath("testotter.junit.oldest");
  }

  /** The current JUnit jars that pass the filter on their file name. */
  static List<Path> currentJunit(final Predicate<String> fileName) {
    return currentJunit().stream().filter(p -> fileName.test(p.getFileName().toString())).toList();
  }

  private static List<Path> classpath(final String property) {
    return Arrays.stream(System.getProperty(property).split(File.pathSeparator))
        .map(Path::of)
        .toList();
  }

  /** A layout with the default source sets, the class path for both compile and run. */
  static ProjectLayout layout(final Path dir, final List<Path> classpath) {
    return layout(dir, classpath, classpath);
  }

  static ProjectLayout layout(
      final Path dir, final List<Path> compileClasspath, final List<Path> runtimeClasspath) {
    return new ProjectLayout(
        dir,
        List.of(dir.resolve("src/main/java")),
        List.of(dir.resolve(SUPPORT)),
        List.of(dir.resolve(MANAGED)),
        List.of(dir.resolve("src/test/java")),
        compileClasspath,
        runtimeClasspath,
        dir.resolve("build/testotter/generate/classes"));
  }

  /** A generated file for the class {@code fqcn} under the managed sources, path relative. */
  static GeneratedFile generated(final String fqcn, final String... lines) {
    return new GeneratedFile(
        Path.of(MANAGED + fqcn.replace('.', '/') + ".java"), String.join("\n", lines) + "\n");
  }
}
