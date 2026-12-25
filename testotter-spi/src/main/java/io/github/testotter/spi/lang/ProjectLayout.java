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
 */
public record ProjectLayout(
    Path projectDir,
    List<Path> mainSources,
    List<Path> supportSources,
    List<Path> managedTestSources,
    List<Path> handWrittenTestSources,
    List<Path> compileClasspath,
    List<Path> testRuntimeClasspath) {

  /** Rejects a missing project directory and copies the lists. */
  public ProjectLayout {
    Objects.requireNonNull(projectDir, "projectDir");
    mainSources = List.copyOf(mainSources);
    supportSources = List.copyOf(supportSources);
    managedTestSources = List.copyOf(managedTestSources);
    handWrittenTestSources = List.copyOf(handWrittenTestSources);
    compileClasspath = List.copyOf(compileClasspath);
    testRuntimeClasspath = List.copyOf(testRuntimeClasspath);
  }
}
