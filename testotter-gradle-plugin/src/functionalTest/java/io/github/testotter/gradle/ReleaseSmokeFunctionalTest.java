package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.GradleRunner;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The 0.1 manual workflow of {@code docs/getting-started.md} on {@code examples/getting-started}
 * (plan T7.6): the plugin applied by ID and version, {@code testotterLock}, {@code check}, then
 * {@code testotter verify} from the CLI distribution. Generation (plan T9.9): {@code
 * testotterGenerate} and {@code testotter generate} with the scripted agent, whose modules the
 * worker and {@code lib/generate/} load. In {@code functionalTest} the artifacts come from the
 * staging repository of this build; {@code releaseSmokeTest} uses the released plugin (Gradle
 * Plugin Portal), libraries (Maven Central) and CLI.
 */
class ReleaseSmokeFunctionalTest {

  private static final String PLUGIN_VERSION = "id(\"io.github.testotter\") version \"0.3.0\"";
  private static final String PORTAL = "        gradlePluginPortal()\n";
  private static final String CENTRAL = "        mavenCentral()\n";
  private static final String WRITE_CLASSPATH = "writeManagedClasspath";

  @TempDir Path dir;

  private Path project;
  private Path cli;

  @BeforeEach
  void copySample() throws IOException {
    dir = dir.toRealPath();
    project = dir.resolve("getting-started");
    copyTree(Path.of(System.getProperty("testotter.sample")), project);
    final String version = System.getProperty("testotter.version");
    replace(
        "build.gradle.kts",
        PLUGIN_VERSION,
        "id(\"io.github.testotter\") version \"" + version + "\"");
    if (!Boolean.getBoolean("testotter.smoke.public")) {
      final String staging =
          "        maven { url = uri(\""
              + Path.of(System.getProperty("testotter.stagingRepo")).toUri()
              + "\") }\n";
      replace("settings.gradle.kts", PORTAL, staging + PORTAL);
      replace("settings.gradle.kts", CENTRAL, staging + CENTRAL);
    }
    cli = unzip(Path.of(System.getProperty("testotter.cliZip")), dir.resolve("cli"));
  }

  @Test
  void aLockedSampleProjectPassesCheckAndTheCliVerify() throws IOException, InterruptedException {
    final BuildResult locked = gradle("testotterLock", "--spec=specs/refund.md");
    final BuildResult checked = gradle("check");
    final Cli verify = cli("verify", "--project-dir", project.toString());

    assertThat(locked.getOutput())
        .contains("locked REFUND-001\nlocked REFUND-002\n")
        .contains("Testotter lock: specs/refund.md, 2 locked, 0 refused");
    assertThat(checked.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(checked.task(":testotterCoverage").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(project.resolve("build/testotter/coverage/coverage.json")).exists();
    assertThat(verify.exitCode()).as(verify.output()).isZero();
    assertThat(verify.output()).contains("Testotter: no problems");
  }

  @Test
  void theScriptedAgentGeneratesWithThePluginAndTheCli() throws IOException, InterruptedException {
    final Path refunds = generating();

    final BuildResult generated = gradle(refunds, "testotterGenerate");
    final BuildResult checked = gradle(refunds, "check", WRITE_CLASSPATH);
    Files.delete(refunds.resolve(GenerateFunctionalTest.CLASS));
    Files.delete(refunds.resolve("testotter/locks/specs/refund.md.lock.json"));
    final String classpath =
        String.join(
            File.pathSeparator,
            refunds.resolve("build/classes/java/main").toString(),
            FunctionalProjects.read(refunds.resolve("build/classpath.txt")));
    final Cli generate =
        cli("generate", "--project-dir", refunds.toString(), "--classpath", classpath);
    final Cli verify = cli("verify", "--project-dir", refunds.toString());

    assertThat(generated.getOutput())
        .contains("Testotter generate: 2 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked");
    assertThat(checked.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(generate.exitCode()).as(generate.output()).isZero();
    assertThat(generate.output()).contains("Testotter generate: 2 accepted");
    assertThat(verify.exitCode()).as(verify.output()).isZero();
  }

  /**
   * The refunds fixture ready for generation, with the plugin by ID and version and a task that
   * writes the runtime class path of the managed tests for the CLI.
   */
  private Path generating() throws IOException {
    final Path refunds = dir.resolve("refunds");
    FunctionalProjects.fixtureFiles(
        "refunds",
        refunds,
        GenerateFunctionalTest.BUILD.replace(
                "id(\"io.github.testotter\")\n",
                "id(\"io.github.testotter\") version \""
                    + System.getProperty("testotter.version")
                    + "\"\n")
            + """

            tasks.register("%s") {
                val classpath: FileCollection = files(configurations.named("testotterTestRuntimeClasspath"))
                val file = layout.buildDirectory.file("classpath.txt")
                inputs.files(classpath)
                outputs.file(file)
                doLast { file.get().asFile.writeText(classpath.asPath) }
            }
            """
                .formatted(WRITE_CLASSPATH));
    final String staging =
        Boolean.getBoolean("testotter.smoke.public")
            ? ""
            : "        maven { url = uri(\""
                + Path.of(System.getProperty("testotter.stagingRepo")).toUri()
                + "\") }\n";
    FunctionalProjects.write(
        refunds.resolve("settings.gradle.kts"),
        "pluginManagement {\n    repositories {\n"
            + staging
            + PORTAL
            + "    }\n}\n\ndependencyResolutionManagement {\n    repositories {\n"
            + staging
            + CENTRAL
            + "    }\n}\n\nrootProject.name = \"refunds\"\n");
    GenerateFunctionalTest.prepare(refunds, "good");
    return refunds;
  }

  private BuildResult gradle(final String... tasks) {
    return gradle(project, tasks);
  }

  private static BuildResult gradle(final Path projectDir, final String... tasks) {
    final List<String> args = new ArrayList<>(List.of(tasks));
    args.addAll(List.of("--configuration-cache", "--warning-mode=fail", "--stacktrace"));
    return GradleRunner.create()
        .withProjectDir(projectDir.toFile())
        .withArguments(args)
        .forwardOutput()
        .build();
  }

  /** The exit code and output of the CLI launcher of the distribution. */
  private record Cli(int exitCode, String output) {}

  private Cli cli(final String... args) throws IOException, InterruptedException {
    final boolean windows =
        System.getProperty("os.name").toLowerCase(Locale.ROOT).startsWith("windows");
    final List<String> command = new ArrayList<>();
    if (windows) {
      command.addAll(List.of("cmd", "/c", cli.resolve("bin/testotter.bat").toString()));
    } else {
      command.addAll(List.of("sh", cli.resolve("bin/testotter").toString()));
    }
    command.addAll(List.of(args));
    final ProcessBuilder builder = new ProcessBuilder(command).redirectErrorStream(true);
    builder.environment().put("JAVA_HOME", System.getProperty("java.home"));
    final Process process = builder.start();
    final String output;
    try (InputStream in = process.getInputStream()) {
      output = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
    assertThat(process.waitFor(5, TimeUnit.MINUTES)).as("the CLI finishes").isTrue();
    return new Cli(process.exitValue(), output);
  }

  private void replace(final String file, final String target, final String replacement) {
    final Path path = project.resolve(file);
    final String text = FunctionalProjects.read(path);
    assertThat(text).contains(target);
    FunctionalProjects.write(path, text.replace(target, replacement));
  }

  private static void copyTree(final Path from, final Path to) throws IOException {
    try (Stream<Path> files = Files.walk(from)) {
      for (final Path file : files.toList()) {
        final Path target = to.resolve(from.relativize(file).toString());
        if (Files.isDirectory(file)) {
          Files.createDirectories(target);
        } else {
          Files.copy(file, target);
        }
      }
    }
  }

  /** Extracts the distribution and returns its single top-level directory. */
  private static Path unzip(final Path zip, final Path to) {
    try (ZipInputStream in = new ZipInputStream(Files.newInputStream(zip))) {
      for (ZipEntry entry = in.getNextEntry(); entry != null; entry = in.getNextEntry()) {
        final Path target = to.resolve(entry.getName()).normalize();
        assertThat(target).startsWithRaw(to);
        if (entry.isDirectory()) {
          Files.createDirectories(target);
        } else {
          Files.createDirectories(target.getParent());
          Files.copy(in, target, StandardCopyOption.REPLACE_EXISTING);
        }
      }
      try (Stream<Path> top = Files.list(to)) {
        return top.findFirst().orElseThrow();
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
