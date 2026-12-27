package io.github.testotter.cli;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Objects;
import picocli.CommandLine;
import picocli.CommandLine.ParameterException;

/**
 * Resolves the path options of a command (LLD §27.1): relative paths are relative to the working
 * directory, whatever {@code --project-dir} says, and paths inside the project become the
 * project-relative {@code /} form the engine expects.
 */
final class CliPaths {

  private final CommandLine command;
  private final Path workingDir;
  private final Path projectDir;

  /**
   * Resolves {@code --project-dir}, which must be a directory.
   *
   * @throws ParameterException if it is not a directory
   */
  CliPaths(final CommandLine command, final Path workingDir, final Path projectDir) {
    this.command = Objects.requireNonNull(command, "command");
    this.workingDir = workingDir.toAbsolutePath().normalize();
    this.projectDir = resolve(projectDir);
    if (!Files.isDirectory(this.projectDir)) {
      throw new ParameterException(
          command, "--project-dir " + slashes(this.projectDir) + " is not a directory");
    }
  }

  /** The absolute, normalised project directory. */
  Path projectDir() {
    return projectDir;
  }

  /** A path option, absolute and normalised. */
  Path resolve(final Path path) {
    return workingDir.resolve(path).normalize();
  }

  /** A directory option, which must exist. */
  Path directory(final String option, final Path path) {
    final Path dir = resolve(path);
    if (!Files.isDirectory(dir)) {
      throw new ParameterException(command, option + " " + slashes(dir) + " is not a directory");
    }
    return dir;
  }

  /**
   * A path option that must lie inside the project, relative to it with {@code /}.
   *
   * @throws ParameterException if the path is outside the project
   */
  String inProject(final String option, final Path path) {
    final Path file = resolve(path);
    if (!file.startsWith(projectDir) || file.equals(projectDir)) {
      throw new ParameterException(
          command,
          option + " " + slashes(file) + " is not inside the project " + slashes(projectDir));
    }
    return slashes(projectDir.relativize(file));
  }

  /** A path with {@code /} separators, for messages and project-relative names. */
  static String slashes(final Path path) {
    return path.toString().replace('\\', '/');
  }
}
