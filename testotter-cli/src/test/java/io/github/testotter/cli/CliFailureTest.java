package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.OutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Exit codes 2 to 4 for failures outside the results: extensions, policy, internal errors. */
class CliFailureTest {

  private static final String RESULTS = CliExitCodeTest.RESULTS;

  @TempDir Path tempDir;

  @Test
  void anExtensionsDirThatIsNotADirectoryExitsWithTwo() {
    final CliFixture fixture = new CliFixture(tempDir);

    final CliFixture.Run run =
        fixture.run("verify", "--extensions-dir", tempDir.resolve("missing").toString());

    assertThat(run.code()).isEqualTo(2);
    assertThat(run.err())
        .startsWith("--extensions-dir ")
        .contains(" is not a directory\nUsage: testotter verify");
  }

  @Test
  void aPolicyDenialExitsWithThreeOnEveryCommand() throws IOException {
    final CliFixture fixture = new CliFixture(tempDir);
    fixture.write("testotter.yaml", "testotter: 1\nextensions: { enabled: [deny-all] }\n");
    final Path extensions = Files.createDirectories(tempDir.resolve("extensions"));
    serviceJar(extensions.resolve("deny-all.jar"));
    Files.writeString(extensions.resolve("notes.txt"), "not a jar\n", StandardCharsets.UTF_8);
    final String dir = extensions.toString();

    for (final String[] command :
        new String[][] {
          {"lint"},
          {"verify"},
          {"coverage", RESULTS, CliFixture.engineResource("results/refunds").toString()},
          {"baseline"},
          {"lock", "--spec", CliFixture.SPEC},
          {"impact"},
          {"config"}
        }) {
      final String[] args = new String[command.length + 2];
      System.arraycopy(command, 0, args, 0, command.length);
      args[command.length] = "--extensions-dir";
      args[command.length + 1] = dir;

      final CliFixture.Run run = fixture.run(args);

      assertThat(run.code()).as(command[0]).isEqualTo(TestotterCli.BLOCKED_BY_POLICY);
      assertThat(run.err()).contains("[TOE-401]").contains("nothing runs here");
    }
  }

  @Test
  void anUnexpectedExceptionExitsWithFourAndPrintsTheStackTrace() {
    final StringWriter err = new StringWriter();

    final int code =
        TestotterCli.failure(new IllegalStateException("boom"), new PrintWriter(err, true));

    assertThat(code).isEqualTo(TestotterCli.INTERNAL_ERROR);
    assertThat(err.toString())
        .startsWith("internal error: java.lang.IllegalStateException: boom\n")
        .contains("\tat io.github.testotter.cli.CliFailureTest")
        .doesNotContain("\r");
  }

  @Test
  void theTraceListsTheCausesOnce() {
    final IllegalStateException cause = new IllegalStateException("root");
    final RuntimeException e = new RuntimeException("outer", cause);
    cause.initCause(e);

    assertThat(TestotterCli.trace(e))
        .startsWith("java.lang.RuntimeException: outer\n\tat ")
        .containsOnlyOnce("Caused by: java.lang.IllegalStateException: root\n")
        .containsOnlyOnce("Caused by: ");
  }

  /** A JAR with only the service file: the class itself is on the test class path. */
  private static void serviceJar(final Path jar) throws IOException {
    try (OutputStream file = Files.newOutputStream(jar);
        ZipOutputStream zip = new ZipOutputStream(file)) {
      zip.putNextEntry(
          new ZipEntry("META-INF/services/io.github.testotter.spi.policy.PolicyEnforcer"));
      zip.write(
          "io.github.testotter.cli.fixtures.DenyAllPolicy\n".getBytes(StandardCharsets.UTF_8));
      zip.closeEntry();
    }
  }
}
