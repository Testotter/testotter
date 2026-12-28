package io.github.testotter.generate.write;

import io.github.testotter.generate.GenerateErrors;
import io.github.testotter.generate.orchestrate.MergedFile;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Writes or deletes managed test classes, UTF-8 with {@code \n} line breaks (LLD §10.6). */
public final class ManagedFiles {

  private final Path projectDir;

  /**
   * Creates the writer.
   *
   * @param projectDir the project directory
   */
  public ManagedFiles(final Path projectDir) {
    this.projectDir = projectDir;
  }

  /**
   * Writes a merged class, or deletes its file if no clause method is left.
   *
   * @param merged the class
   * @throws io.github.testotter.model.TestotterException {@code TOE-908} if the file cannot be
   *     written or deleted
   */
  public void write(final MergedFile merged) {
    final Path file = projectDir.resolve(merged.file());
    try {
      if (merged.source().isPresent()) {
        Files.createDirectories(file.getParent());
        Files.writeString(file, merged.source().get(), StandardCharsets.UTF_8);
      } else {
        Files.deleteIfExists(file);
      }
    } catch (IOException e) {
      throw GenerateErrors.unwritable(merged.file().toString().replace('\\', '/'), e);
    }
  }
}
