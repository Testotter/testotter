package com.acme.testotter;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The extension JAR, enabled through {@code testotter.yaml} of a sample project, changes what the
 * installed CLI does (plan T10.6): a model other than the allowed one is denied with exit code 3,
 * and the extra redaction shows in the audit count.
 */
class SampleExtensionAcceptanceTest {

  private static final long TIMEOUT_MINUTES = 5;
  private static final String AUDIT = "build/acme-audit/audit.tsv";
  private static final List<String> OTHERS =
      List.of("acme-model-policy", "acme-audit", "acme-guardrails", "acme-steering");

  @TempDir Path tempDir;

  /** One CLI run: exit code and the merged standard output and error. */
  private record Run(int code, String out) {}

  private Path project(final String name, final String model, final List<String> enabled)
      throws IOException {
    final Path dir = tempDir.resolve(name);
    copy(dir);
    Files.writeString(
        dir.resolve("testotter.yaml"),
        "testotter: 1\n"
            + "agent:\n"
            + "  generate: { adapter: scripted, settings: { dir: scripted, model: "
            + model
            + " } }\n"
            + "extensions:\n"
            + "  enabled: ["
            + String.join(", ", enabled)
            + "]\n"
            + "  acme-audit: { settings: { file: "
            + AUDIT
            + " } }\n",
        StandardCharsets.UTF_8);
    final Path extensions = Files.createDirectories(tempDir.resolve("extensions"));
    final Path jar = Path.of(System.getProperty("acme.extensionJar"));
    if (!Files.exists(extensions.resolve(jar.getFileName().toString()))) {
      Files.copy(jar, extensions.resolve(jar.getFileName().toString()));
    }
    return dir;
  }

  private static void copy(final Path target) throws IOException {
    final Path source;
    try {
      source = Path.of(SampleExtensionAcceptanceTest.class.getResource("/sample-project").toURI());
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
    try (Stream<Path> files = Files.walk(source)) {
      for (final Path file : files.toList()) {
        final Path copy = target.resolve(source.relativize(file).toString().replace('\\', '/'));
        if (Files.isDirectory(file)) {
          Files.createDirectories(copy);
        } else {
          Files.copy(file, copy);
        }
      }
    }
  }

  /** Runs {@code testotter generate} in the project directory, as a developer would. */
  private Run generate(final Path dir) throws IOException, InterruptedException {
    final Path home = Path.of(System.getProperty("testotter.distribution"));
    final List<String> command = new ArrayList<>();
    if (System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows")) {
      command.addAll(List.of("cmd.exe", "/c", home.resolve("bin/testotter.bat").toString()));
    } else {
      command.add(home.resolve("bin/testotter").toString());
    }
    command.addAll(
        List.of("generate", "--extensions-dir", tempDir.resolve("extensions").toString()));
    final ProcessBuilder builder =
        new ProcessBuilder(command).directory(dir.toFile()).redirectErrorStream(true);
    builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
    final Process process = builder.start();
    final String out = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
    if (!process.waitFor(TIMEOUT_MINUTES, TimeUnit.MINUTES)) {
      process.destroyForcibly();
      throw new IllegalStateException("testotter generate did not end");
    }
    return new Run(process.exitValue(), out);
  }

  /** The columns of the only line of the Acme audit file. */
  private static String[] auditLine(final Path dir) throws IOException {
    final List<String> lines = Files.readAllLines(dir.resolve(AUDIT), StandardCharsets.UTF_8);
    assertThat(lines).hasSize(1);
    return lines.get(0).split("\t", -1);
  }

  private static List<String> all() {
    final List<String> all = new ArrayList<>(OTHERS);
    all.add("acme-redaction");
    return all;
  }

  @Test
  void aModelOtherThanTheAllowedOneIsDeniedWithExitCode3() throws Exception {
    final Path dir = project("denied", "claude-opus", all());

    final Run run = generate(dir);

    assertThat(run.code()).as(run.out()).isEqualTo(3);
    assertThat(run.out())
        .contains("TOE-401")
        .contains(
            "policy acme-model-policy denied the generate call to scripted model claude-opus");
    final String[] audit = auditLine(dir);
    assertThat(audit[2]).isEqualTo("denied");
    assertThat(audit[4]).isEqualTo("claude-opus");
    assertThat(audit[10])
        .isEqualTo(
            "Acme allows only the model acme-approved-model, the call names model claude-opus");
  }

  @Test
  void theAllowedModelRunsAndTheExtraRedactionShowsInTheAuditCount() throws Exception {
    final Path with = project("with", "acme-approved-model", all());
    final Path without = project("without", "acme-approved-model", OTHERS);

    final Run redacted = generate(with);
    final Run plain = generate(without);

    assertThat(redacted.code()).as(redacted.out()).isZero();
    assertThat(plain.code()).as(plain.out()).isZero();
    final String[] withAcme = auditLine(with);
    final String[] withoutAcme = auditLine(without);
    assertThat(withAcme[2]).isNotEqualTo("denied");
    assertThat(Integer.parseInt(withAcme[6])).isEqualTo(Integer.parseInt(withoutAcme[6]) + 1);
    assertThat(Files.readString(with.resolve("build/testotter/audit/audit.jsonl")))
        .contains("\"redactions\":" + withAcme[6]);
  }
}
