package io.github.testotter.core.coverage;

import io.github.testotter.spi.lang.TestStatus;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

/**
 * Reads the JUnit Platform Open Test Reporting XML files of a build and maps them to test IDs (LLD
 * §13).
 */
public final class TestResultReader {

  private TestResultReader() {}

  /**
   * Reads every {@code *.xml} file below the given directories, at any depth.
   *
   * <p>A test ID is {@code className#methodName} of the {@code methodSource} of a reported node.
   * All nodes of one test ID aggregate, across invocations, files and directories: the test is
   * {@code FAILED} if any node failed, errored or did not finish, {@code PASSED} if every node
   * passed, and {@code SKIPPED} otherwise.
   *
   * @param reportDirectories the report directories; a directory that does not exist is listed in
   *     {@link TestResults#missingDirectories()}
   * @return the test results
   * @throws io.github.testotter.model.TestotterException {@code TOE-501} if a report cannot be read
   *     or parsed
   */
  public static TestResults read(final List<Path> reportDirectories) {
    final Map<String, TestStatus> statuses = new HashMap<>();
    final List<Path> missing = new ArrayList<>();
    for (final Path directory : reportDirectories) {
      if (Files.isDirectory(directory)) {
        for (final Path file : reportFiles(directory)) {
          OpenTestReport.parse(file).forEach((id, status) -> merge(statuses, id, status));
        }
      } else {
        missing.add(directory);
      }
    }
    return new TestResults(statuses, missing);
  }

  static void merge(
      final Map<String, TestStatus> statuses, final String testId, final TestStatus status) {
    statuses.merge(testId, status, TestResultReader::combine);
  }

  private static TestStatus combine(final TestStatus left, final TestStatus right) {
    return rank(left) >= rank(right) ? left : right;
  }

  private static int rank(final TestStatus status) {
    return switch (status) {
      case PASSED -> 0;
      case SKIPPED -> 1;
      case FAILED -> 2;
    };
  }

  private static List<Path> reportFiles(final Path directory) {
    try (Stream<Path> files = Files.walk(directory)) {
      return files
          .filter(file -> file.getFileName().toString().endsWith(".xml"))
          .filter(Files::isRegularFile)
          .sorted()
          .toList();
    } catch (IOException | UncheckedIOException e) {
      throw CoverageErrors.report(directory.toString(), e.getMessage(), e);
    }
  }
}
