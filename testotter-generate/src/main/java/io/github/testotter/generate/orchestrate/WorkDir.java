package io.github.testotter.generate.orchestrate;

import io.github.testotter.generate.GenerateErrors;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * The work directory of agent calls (LLD §10.3, §18). A model agent reads no files, so it gets the
 * project directory (the {@code scripted} adapter finds its responses there). A CLI agent gets an
 * empty directory, {@code build/testotter/generate/work}: the prompt already holds every admitted,
 * redacted text, so no project file is copied, and method bodies stay out unless the spec sets
 * {@code contextBodies} (D9). The agent writes its answer to {@link #ANSWER_FILE} in it; the
 * directory is emptied before and after each call.
 */
final class WorkDir {

  /** The answer file, relative to the work directory, as the prompt names it. */
  static final String ANSWER_FILE = "answer.json";

  private final Path projectDir;
  private final Path dir;

  WorkDir(final Path projectDir, final Path outputDir) {
    this.projectDir = projectDir;
    this.dir = outputDir.resolve("generate/work");
  }

  Path projectDir() {
    return projectDir;
  }

  /** The file the agent writes its answer to. */
  Path answer() {
    return dir.resolve(ANSWER_FILE);
  }

  /** Creates the directory, empty. */
  Path prepare() {
    clean();
    try {
      Files.createDirectories(dir);
    } catch (IOException e) {
      throw GenerateErrors.unwritable(dir.toString().replace('\\', '/'), e);
    }
    return dir;
  }

  /** Deletes the directory with everything in it. */
  void clean() {
    if (!Files.exists(dir)) {
      return;
    }
    try (Stream<Path> files = Files.walk(dir)) {
      final List<Path> all = files.sorted(Comparator.reverseOrder()).toList();
      for (final Path file : all) {
        Files.delete(file);
      }
    } catch (IOException e) {
      throw GenerateErrors.unwritable(dir.toString().replace('\\', '/'), e);
    }
  }
}
