package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The installed distribution, through its start script (plan T9.8): the JVM's class-loading log
 * shows that {@code verify} never opens {@code lib/generate/}, and {@code generate} with the
 * scripted agent, then {@code verify}, pass end to end.
 */
class DistributionTest {

  private static final long TIMEOUT_MINUTES = 5;

  @TempDir Path tempDir;

  /** One run of the start script. */
  private record Run(int code, String out, List<String> loaded) {}

  @Test
  void generateThenVerifyPassesAndVerifyNeverOpensTheGenerationClassPath()
      throws IOException, InterruptedException {
    final GenerateProject project = new GenerateProject(tempDir).good();

    final Run generate = run("generate.log", "generate", "--classpath", project.classpath);
    final Run verify = run("verify.log", "verify", "--classpath", project.classpath);

    assertThat(generate.code()).as(generate.out()).isZero();
    assertThat(generate.out())
        .contains("ACCEPTED specs/refund.md REFUND-001\nACCEPTED specs/refund.md REFUND-002\n");
    assertThat(generate.loaded())
        .anyMatch(line ->
            line.contains(" io.github.testotter.generate.DefaultGenerationService ")
                && line.contains("/lib/generate/testotter-generate-"));
    assertThat(verify.code()).as(verify.out()).isZero();
    assertThat(verify.loaded()).isNotEmpty().noneMatch(line -> line.contains("/lib/generate/"));
    assertThat(verify.loaded()).noneMatch(line -> line.contains(" io.github.testotter.generate."));
  }

  private Run run(final String log, final String... args) throws IOException, InterruptedException {
    final Path home = Path.of(System.getProperty("testotter.distribution"));
    final boolean windows =
        System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
    final List<String> command = new ArrayList<>();
    if (windows) {
      command.addAll(List.of("cmd.exe", "/c", home.resolve("bin/testotter.bat").toString()));
    } else {
      command.add(home.resolve("bin/testotter").toString());
    }
    command.addAll(List.of(args));
    command.addAll(List.of("--project-dir", tempDir.resolve("refunds").toString()));
    final ProcessBuilder builder =
        new ProcessBuilder(command).directory(tempDir.toFile()).redirectErrorStream(true);
    builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
    // A relative file name: a drive letter's colon would end the -Xlog option on Windows.
    builder.environment().put("JAVA_OPTS", "-Xlog:class+load=info:file=" + log);
    final Process process = builder.start();
    final String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
      process.destroyForcibly();
      throw new IllegalStateException("testotter " + args[0] + " did not end");
    }
    return new Run(
        process.exitValue(),
        out,
        Files.readAllLines(tempDir.resolve(log), StandardCharsets.UTF_8).stream()
            .map(line -> line.replace('\\', '/'))
            .toList());
  }
}
