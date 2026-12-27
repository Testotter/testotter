package io.github.testotter.cli;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * A copy of the {@code refunds} fixture project of the core pipeline tests (plan T4.4), the same
 * project the engine tests of T6.4 run on, and in-process runs of the CLI over it.
 */
final class CliFixture {

  /** The engine clock. */
  static final Instant NOW = Instant.parse("2027-01-10T09:00:00Z");

  static final String SPEC = "specs/refund.md";
  static final String TEST = "src/testotterTest/java/com/acme/RefundSpecTest.java";

  final Path dir;

  CliFixture(final Path tempDir) {
    this.dir = tempDir.resolve("refunds");
    TestFiles.copy(
        Path.of(System.getProperty("testotter.pipelineFixtures"), "projects/refunds"), dir);
  }

  /** The result of one CLI run. */
  record Run(int code, String out, String err) {}

  /**
   * Runs a command on the project from inside it: {@code --project-dir} (absolute) follows the
   * arguments.
   */
  Run run(final String... args) {
    final List<String> all = new ArrayList<>(Arrays.asList(args));
    all.add("--project-dir");
    all.add(dir.toString());
    return runFrom(dir, all.toArray(String[]::new));
  }

  /** Runs the CLI with exactly these arguments in the working directory of the test JVM. */
  static Run runRaw(final String... args) {
    return runFrom(Path.of(""), args);
  }

  /** Runs the CLI with exactly these arguments in a working directory. */
  static Run runFrom(final Path workingDir, final String... args) {
    final StringWriter out = new StringWriter();
    final StringWriter err = new StringWriter();
    final int code =
        new TestotterCli(Clock.fixed(NOW, ZoneOffset.UTC), workingDir)
            .execute(args, new PrintWriter(out), new PrintWriter(err));
    return new Run(code, out.toString(), err.toString());
  }

  /** A file of the engine's test resources (goldens and test results of T6.4). */
  static Path engineResource(final String name) {
    return Path.of(System.getProperty("testotter.engineTestResources"), name);
  }

  String read(final String file) {
    return TestFiles.readFile(dir.resolve(file));
  }

  void write(final String file, final String text) {
    try {
      Files.createDirectories(dir.resolve(file).getParent());
      Files.writeString(dir.resolve(file), text, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  /** Replaces text that must occur in the file. */
  void replace(final String file, final String target, final String replacement) {
    final String text = read(file);
    if (!text.contains(target)) {
      throw new IllegalArgumentException(target + " not in " + file);
    }
    write(file, text.replace(target, replacement));
  }

  /** Edits the managed test of {@code REFUND-001}, so verify reports {@code TEST_EDITED}. */
  void editManagedTest() {
    replace(TEST, "Orders.amount(\"10.00\"), 10)", "Orders.amount(\"10.00\"), 9)");
  }
}
