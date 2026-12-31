package io.github.testotter.spi.lang;

import io.github.testotter.model.Level;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Source directories and class paths of a project, supplied by the front end (LLD §9.1).
 *
 * @param projectDir the project directory
 * @param mainSources production source roots
 * @param supportSources developer-owned support source roots
 * @param managedTestSources managed (generated) test source roots: the unit root first, then the
 *     integration root ({@link #managedRoot(Level)})
 * @param handWrittenTestSources hand-written test source roots
 * @param compileClasspath compile class path of the tests (of unit tests, when the integration
 *     class paths differ)
 * @param testRuntimeClasspath runtime class path of the tests (of unit tests, when the integration
 *     class paths differ)
 * @param integrationCompileClasspath compile class path of integration tests
 * @param integrationRuntimeClasspath runtime class path of integration tests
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
    List<Path> integrationCompileClasspath,
    List<Path> integrationRuntimeClasspath,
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
    integrationCompileClasspath = List.copyOf(integrationCompileClasspath);
    integrationRuntimeClasspath = List.copyOf(integrationRuntimeClasspath);
  }

  /**
   * Creates a layout whose integration tests use the same class paths as unit tests.
   *
   * @param projectDir the project directory
   * @param mainSources production source roots
   * @param supportSources developer-owned support source roots
   * @param managedTestSources managed (generated) test source roots: the unit root first, then the
   *     integration root ({@link #managedRoot(Level)})
   * @param handWrittenTestSources hand-written test source roots
   * @param compileClasspath compile class path of the tests
   * @param testRuntimeClasspath runtime class path of the tests
   * @param outputDir the directory {@code LanguageAdapter.compile} writes generated classes to
   */
  public ProjectLayout(
      final Path projectDir,
      final List<Path> mainSources,
      final List<Path> supportSources,
      final List<Path> managedTestSources,
      final List<Path> handWrittenTestSources,
      final List<Path> compileClasspath,
      final List<Path> testRuntimeClasspath,
      final Path outputDir) {
    this(
        projectDir,
        mainSources,
        supportSources,
        managedTestSources,
        handWrittenTestSources,
        compileClasspath,
        testRuntimeClasspath,
        compileClasspath,
        testRuntimeClasspath,
        outputDir);
  }

  /**
   * Creates a layout with the default output directory, {@link #DEFAULT_OUTPUT_DIR} in the project
   * directory, whose integration tests use the same class paths as unit tests.
   *
   * @param projectDir the project directory
   * @param mainSources production source roots
   * @param supportSources developer-owned support source roots
   * @param managedTestSources managed (generated) test source roots: the unit root first, then the
   *     integration root ({@link #managedRoot(Level)})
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

  /**
   * Returns the managed test source root of a level: the first root for {@code unit}, the second
   * for {@code integration} (LLD §9.1).
   *
   * @param level the level of a spec
   * @return the root
   * @throws IllegalStateException if the layout has no managed root for the level
   */
  public Path managedRoot(final Level level) {
    final int index = level == Level.UNIT ? 0 : 1;
    if (managedTestSources.size() <= index) {
      throw new IllegalStateException("the layout has no managed test source root for " + level);
    }
    return managedTestSources.get(index);
  }

  /**
   * Returns the layout that compiles and runs the tests of a level (LLD §9.5): this layout for
   * {@code unit}; for {@code integration}, a copy whose {@code compileClasspath} and {@code
   * testRuntimeClasspath} are the integration class paths.
   *
   * @param level the level of a spec
   * @return the layout
   */
  public ProjectLayout forLevel(final Level level) {
    if (level == Level.UNIT) {
      return this;
    }
    return new ProjectLayout(
        projectDir,
        mainSources,
        supportSources,
        managedTestSources,
        handWrittenTestSources,
        integrationCompileClasspath,
        integrationRuntimeClasspath,
        integrationCompileClasspath,
        integrationRuntimeClasspath,
        outputDir);
  }
}
