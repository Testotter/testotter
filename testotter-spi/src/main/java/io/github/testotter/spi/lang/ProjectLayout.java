package io.github.testotter.spi.lang;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Source directories and class paths of a project, supplied by the front end (LLD §9.1).
 *
 * @param projectDir the project directory
 * @param mainSources production source roots
 * @param supportSources developer-owned support source roots
 * @param managedTestSources managed (generated) test source roots
 * @param handWrittenTestSources hand-written test source roots
 * @param compileClasspath compile class path of the tests
 * @param testRuntimeClasspath runtime class path of the tests
 * @param outputDir the directory {@code LanguageAdapter.compile} writes generated classes to (LLD
 *     §9.5); by default {@link #DEFAULT_OUTPUT_DIR} in the project directory
 */
public record ProjectLayout(
    Path projectDir,
    List<Path> mainSources,
    List<Path> supportSources,
    List<Path> managedTestSources,
    List<Path> handWrittenTestSources,
    List<Path> compileClasspath,
    List<Path> testRuntimeClasspath,
    Path outputDir) {

  /** The default {@code outputDir}, relative to the project directory. */
  public static final String DEFAULT_OUTPUT_DIR = "build/testotter/generate/classes";

  /** Rejects a missing project or output directory and copies the lists. */
  public ProjectLayout {
    Objects.requireNonNull(projectDir, "projectDir");
    Objects.requireNonNull(outputDir, "outputDir");
    mainSources = List.copyOf(mainSources);
    supportSources = List.copyOf(supportSources);
    managedTestSources = List.copyOf(managedTestSources);
    handWrittenTestSources = List.copyOf(handWrittenTestSources);
    compileClasspath = List.copyOf(compileClasspath);
    testRuntimeClasspath = List.copyOf(testRuntimeClasspath);
  }

  /**
   * Creates a layout with the default output directory, {@link #DEFAULT_OUTPUT_DIR} in the project
   * directory.
   *
   * @param projectDir the project directory
   * @param mainSources production source roots
   * @param supportSources developer-owned support source roots
   * @param managedTestSources managed (generated) test source roots
   * @param handWrittenTestSources hand-written test source roots
   * @param compileClasspath compile class path of the tests
   * @param testRuntimeClasspath runtime class path of the tests
   */
  public ProjectLayout(
      final Path projectDir,
      final List<Path> mainSources,
      final List<Path> supportSources,
      final List<Path> managedTestSources,
      final List<Path> handWrittenTestSources,
      final List<Path> compileClasspath,
      final List<Path> testRuntimeClasspath) {
    this(
        projectDir,
        mainSources,
        supportSources,
        managedTestSources,
        handWrittenTestSources,
        compileClasspath,
        testRuntimeClasspath,
        Objects.requireNonNull(projectDir, "projectDir").resolve(DEFAULT_OUTPUT_DIR));
  }
}
