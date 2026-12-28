package io.github.testotter.agent.claudecode;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * A fake {@code claude} executable, started by the scripts of {@link FakeCli}. It records its
 * arguments, environment, standard input, working directory and files, then behaves as the system
 * property {@code fake.mode} says. It uses the JDK only, so its class path is the test classes.
 */
public final class FakeClaude {

  /** The content of the output file in the {@code ok} mode. */
  static final String OUTPUT = "{\"status\":\"ok\"}";

  /** The result of a successful run. */
  static final String SUCCESS =
      "{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":false,\"result\":\"done\","
          + "\"num_turns\":2,\"total_cost_usd\":0.0123,"
          + "\"usage\":{\"input_tokens\":1,\"output_tokens\":1},"
          + "\"modelUsage\":{"
          + "\"claude-opus-5-6\":{\"inputTokens\":100,\"outputTokens\":20,"
          + "\"cacheReadInputTokens\":30,\"cacheCreationInputTokens\":5,\"costUSD\":0.012},"
          + "\"claude-haiku-4-5\":{\"inputTokens\":10,\"outputTokens\":2,\"costUSD\":0.0003}}}";

  private FakeClaude() {}

  /**
   * Runs the fake.
   *
   * @param args the CLI arguments
   * @throws IOException if a file cannot be written, which fails the run
   * @throws InterruptedException if a wait is interrupted
   */
  // Writes the process's standard streams directly: Checkstyle forbids System.out and System.err.
  @SuppressWarnings("PMD.AvoidFileStream")
  public static void main(final String[] args) throws IOException, InterruptedException {
    final String mode = System.getProperty("fake.mode", "ok");
    final Path cwd = Path.of("").toAbsolutePath();
    final String record = System.getProperty("fake.record", "");
    if (!record.isEmpty()) {
      record(Path.of(record), cwd, List.of(args));
    }
    final Path out = cwd.resolve(System.getProperty("fake.out", "TckTest.java"));
    switch (mode) {
      case "hang" -> TimeUnit.SECONDS.sleep(60);
      case "hangchild" -> hangWithChild(Path.of(record));
      case "nofile" -> print(SUCCESS);
      case "symlink" -> {
        final Path target = cwd.resolveSibling("outside.json");
        Files.writeString(target, OUTPUT, StandardCharsets.UTF_8);
        Files.createDirectories(out.getParent());
        Files.createSymbolicLink(out, target);
        print(SUCCESS);
      }
      case "big" -> {
        write(out, "x".repeat((int) WorkingCopy.MAX_OUTPUT_BYTES + 1));
        print(SUCCESS);
      }
      case "unreadable" -> {
        write(out, OUTPUT);
        Files.setPosixFilePermissions(
            out, java.nio.file.attribute.PosixFilePermissions.fromString("---------"));
        print(SUCCESS);
      }
      case "locked" -> {
        final Path locked = Files.createDirectories(cwd.resolve("locked"));
        Files.writeString(locked.resolve("file.txt"), "x", StandardCharsets.UTF_8);
        Files.setPosixFilePermissions(
            locked, java.nio.file.attribute.PosixFilePermissions.fromString("r-x------"));
        write(out, OUTPUT);
        print(SUCCESS);
      }
      case "badutf8" -> {
        Files.createDirectories(out.getParent());
        Files.write(out, new byte[] {'{', (byte) 0xC3, '}'});
        print(SUCCESS);
      }
      case "error" -> {
        print(
            "{\"type\":\"result\",\"subtype\":\"success\",\"is_error\":true,"
                + "\"result\":\"Invalid API key\",\"total_cost_usd\":0}");
        System.exit(1);
      }
      case "leak" -> {
        try (OutputStream err = new FileOutputStream(FileDescriptor.err)) {
          err.write(
              ("auth failed for key " + System.getenv("ANTHROPIC_API_KEY") + "\n")
                  .getBytes(StandardCharsets.UTF_8));
        }
        System.exit(2);
      }
      default -> {
        write(out, OUTPUT);
        print(SUCCESS);
      }
    }
  }

  private static void hangWithChild(final Path record) throws IOException, InterruptedException {
    final String java = ProcessHandle.current().info().command().orElseThrow();
    final Process child =
        new ProcessBuilder(
                java,
                "-Dfake.mode=hang",
                "-cp",
                System.getProperty("java.class.path"),
                FakeClaude.class.getName())
            .start();
    Files.writeString(
        record.resolve("child.pid"), Long.toString(child.pid()), StandardCharsets.UTF_8);
    TimeUnit.SECONDS.sleep(60);
  }

  private static void record(final Path dir, final Path cwd, final List<String> args)
      throws IOException {
    Files.createDirectories(dir);
    Files.writeString(dir.resolve("cwd.txt"), cwd.toString(), StandardCharsets.UTF_8);
    Files.writeString(dir.resolve("args.txt"), String.join("\n", args), StandardCharsets.UTF_8);
    final Map<String, String> env = new TreeMap<>(System.getenv());
    final StringBuilder text = new StringBuilder();
    env.forEach((k, v) -> text.append(k).append('=').append(v).append('\n'));
    Files.writeString(dir.resolve("env.txt"), text, StandardCharsets.UTF_8);
    Files.write(dir.resolve("stdin.txt"), System.in.readAllBytes());
    final int system = args.indexOf("--append-system-prompt-file");
    if (system >= 0) {
      Files.copy(
          Path.of(args.get(system + 1)),
          dir.resolve("system.txt"),
          StandardCopyOption.REPLACE_EXISTING);
    }
    try (Stream<Path> files = Files.walk(cwd)) {
      Files.writeString(
          dir.resolve("files.txt"),
          String.join(
              "\n",
              files
                  .filter(p -> !p.equals(cwd))
                  .map(p -> cwd.relativize(p).toString().replace('\\', '/'))
                  .sorted()
                  .toList()),
          StandardCharsets.UTF_8);
    }
  }

  private static void write(final Path out, final String text) throws IOException {
    Files.createDirectories(out.getParent());
    Files.writeString(out, text, StandardCharsets.UTF_8);
  }

  // Writes the process's standard output directly: Checkstyle forbids System.out.
  @SuppressWarnings("PMD.AvoidFileStream")
  private static void print(final String text) throws IOException {
    try (OutputStream stdout = new FileOutputStream(FileDescriptor.out)) {
      stdout.write(text.getBytes(StandardCharsets.UTF_8));
    }
  }
}
