package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code testotterGenerate} with the scripted agent on the {@code refunds} fixture without its
 * managed class and lock (plan T9.9): the worker JVM resolves {@code testotterGenerator} from the
 * staging repository and has the formatter flags, and {@code check} never resolves it.
 */
class GenerateFunctionalTest {

  /** Marks each resolution of {@code testotterGenerator} in the build output. */
  static final String RESOLVED = "resolving testotterGenerator";

  static final String BUILD =
      """
      plugins {
          id("io.github.testotter")
      }

      java {
          toolchain {
              languageVersion = JavaLanguageVersion.of(21)
          }
      }

      dependencies {
          testotterTestImplementation("org.assertj:assertj-core:%2$s")
          testImplementation(platform("org.junit:junit-bom:%1$s"))
          testImplementation("org.junit.jupiter:junit-jupiter")
          testImplementation("org.assertj:assertj-core:%2$s")
          testRuntimeOnly("org.junit.platform:junit-platform-launcher")
      }

      tasks.test {
          useJUnitPlatform()
      }

      configurations.testotterGenerator {
          incoming.beforeResolve {
              println("%3$s")
          }
      }
      """
          .formatted(
              System.getProperty("testotter.junit"),
              System.getProperty("testotter.assertj"),
              RESOLVED);

  static final String CLASS = "src/testotterTest/java/com/acme/RefundServiceSpecTest.java";

  @TempDir Path dir;

  /** The refunds fixture without its managed class and lock, with a scripted answer. */
  static Path project(final Path dir, final String answer) throws IOException {
    final Path project = FunctionalProjects.fixture("refunds", dir, BUILD);
    prepare(project, answer);
    return project;
  }

  /** Deletes the managed class and lock, and copies {@code projects/generate/<answer>}. */
  static void prepare(final Path project, final String answer) throws IOException {
    Files.delete(project.resolve("src/testotterTest/java/com/acme/RefundSpecTest.java"));
    Files.delete(project.resolve("testotter/locks/specs/refund.md.lock.json"));
    final Path from;
    try {
      from =
          Path.of(GenerateFunctionalTest.class.getResource("/projects/generate/" + answer).toURI());
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
    try (Stream<Path> files = Files.walk(from)) {
      for (final Path file : files.filter(Files::isRegularFile).toList()) {
        final Path target = project.resolve(from.relativize(file).toString());
        Files.createDirectories(target.getParent());
        Files.copy(file, target);
      }
    }
  }

  @Test
  void generateThenCheckPassesAndCheckNeverResolvesTheGenerator() throws IOException {
    final Path project = project(dir, "good");

    final BuildResult check = FunctionalProjects.runner(project, "check").buildAndFail();
    final BuildResult generated = FunctionalProjects.runner(project, "testotterGenerate").build();
    final BuildResult checked = FunctionalProjects.runner(project, "check").build();

    assertThat(check.getOutput()).contains("MISSING_TEST").doesNotContain(RESOLVED);
    assertThat(generated.task(":testotterGenerate").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(generated.getOutput())
        .contains(RESOLVED)
        .contains("ACCEPTED specs/refund.md REFUND-001\nACCEPTED specs/refund.md REFUND-002\n")
        .contains("Testotter generate: 2 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked")
        .doesNotContain("TOE-907");
    assertThat(FunctionalProjects.read(project.resolve(CLASS)))
        .contains("class RefundServiceSpecTest");
    assertThat(checked.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(checked.task(":testotterTest").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(checked.getOutput()).doesNotContain(RESOLVED);
  }

  @Test
  void generateAndCheckRunInOneBuild() throws IOException {
    final Path project = project(dir, "good");

    final BuildResult result =
        FunctionalProjects.runner(project, "check", "testotterGenerate").build();

    assertThat(result.task(":testotterGenerate").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(result.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
  }

  @Test
  void aStrictRunFailsWithTheReportAndAPlanWritesNoClass() throws IOException {
    final Path project = project(dir, "ambiguous");

    final BuildResult plan =
        FunctionalProjects.runner(project, "testotterGenerate", "--plan", "--clause=REFUND-001")
            .build();
    final BuildResult strict =
        FunctionalProjects.runner(
                project, "testotterGenerate", "--strict", "--spec=specs/refund.md")
            .buildAndFail();

    assertThat(plan.getOutput()).contains("SKIPPED specs/refund.md REFUND-001: dry run");
    assertThat(strict.getOutput())
        .contains("AMBIGUOUS specs/refund.md REFUND-001")
        .contains("0 accepted, 2 ambiguous, 0 failed, 0 skipped, 0 blocked")
        .doesNotContain("A failure occurred while executing");
    assertThat(project.resolve(CLASS)).doesNotExist();
  }
}
