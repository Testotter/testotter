package io.github.testotter.agent.claudecode;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Locale;

/**
 * Writes a fake {@code claude} executable: a POSIX {@code sh} script, or a {@code .cmd} file on
 * Windows, that starts {@link FakeClaude} in a new JVM with a mode and a record directory.
 */
final class FakeCli {

  static final boolean WINDOWS =
      System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");

  private FakeCli() {}

  /**
   * Writes the fake into {@code dir}.
   *
   * @param dir the directory of the fake, created if needed
   * @param mode the {@link FakeClaude} mode
   * @param record the directory the fake records into
   * @param out the output file the fake writes, relative to its working directory
   * @return the fake executable, {@code claude} or {@code claude.cmd}
   */
  static Path write(final Path dir, final String mode, final Path record, final String out)
      throws IOException {
    Files.createDirectories(dir);
    final String java = ProcessHandle.current().info().command().orElseThrow();
    final String classes = classes();
    final String main = FakeClaude.class.getName();
    if (WINDOWS) {
      final Path script = dir.resolve("claude.cmd");
      Files.writeString(
          script,
          "@echo off\r\n\""
              + java
              + "\" -Dfake.mode="
              + mode
              + " \"-Dfake.record="
              + record
              + "\" \"-Dfake.out="
              + out
              + "\" -cp \""
              + classes
              + "\" "
              + main
              + " %*\r\n",
          StandardCharsets.UTF_8);
      return script;
    }
    final Path script = dir.resolve("claude");
    Files.writeString(
        script,
        "#!/bin/sh\nexec '"
            + java
            + "' -Dfake.mode="
            + mode
            + " '-Dfake.record="
            + record
            + "' '-Dfake.out="
            + out
            + "' -cp '"
            + classes
            + "' "
            + main
            + " \"$@\"\n",
        StandardCharsets.UTF_8);
    Files.setPosixFilePermissions(script, PosixFilePermissions.fromString("rwxr-xr-x"));
    return script;
  }

  private static String classes() {
    try {
      return Path.of(FakeClaude.class.getProtectionDomain().getCodeSource().getLocation().toURI())
          .toString();
    } catch (final URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  /** Creates a symbolic link; tells whether the platform allows it. */
  static boolean link(final Path link, final Path target) {
    try {
      Files.createSymbolicLink(link, target);
      return true;
    } catch (final IOException | UnsupportedOperationException e) {
      return false;
    }
  }
}
