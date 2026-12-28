package io.github.testotter.lang.java;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.regex.Pattern;

/** File and text helpers of compile and run (LLD §9.5). */
final class CompileFiles {

  private static final Pattern LINE_BREAK = Pattern.compile("\r\n|\r");

  private CompileFiles() {}

  /** Text with {@code \n} line breaks only. */
  static String normalize(final String text) {
    return LINE_BREAK.matcher(text).replaceAll("\n");
  }

  /**
   * Deletes {@code dir} with its content and creates it empty.
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-922} if that fails
   */
  static void recreate(final Path dir) {
    try {
      if (Files.exists(dir)) {
        Files.walkFileTree(
            dir,
            new SimpleFileVisitor<>() {
              @Override
              public FileVisitResult visitFile(final Path file, final BasicFileAttributes attrs)
                  throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
              }

              @Override
              public FileVisitResult postVisitDirectory(final Path directory, final IOException e)
                  throws IOException {
                if (e != null) {
                  throw e;
                }
                Files.delete(directory);
                return FileVisitResult.CONTINUE;
              }
            });
      }
      Files.createDirectories(dir);
    } catch (IOException e) {
      throw JavaErrors.outputFailed(dir, e);
    }
  }
}
