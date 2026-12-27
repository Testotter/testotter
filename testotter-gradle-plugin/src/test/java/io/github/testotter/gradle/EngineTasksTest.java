package io.github.testotter.gradle;

import static io.github.testotter.gradle.PluginFixtures.dsl;
import static io.github.testotter.gradle.PluginFixtures.lint;
import static io.github.testotter.gradle.PluginFixtures.read;
import static io.github.testotter.gradle.PluginFixtures.refunds;
import static io.github.testotter.gradle.PluginFixtures.verify;
import static io.github.testotter.gradle.PluginFixtures.write;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.LintOptions;
import io.github.testotter.engine.LintResult;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarOutputStream;
import org.gradle.api.Project;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The actions of {@code testotterLint} and {@code testotterVerify} (LLD §16.4). */
class EngineTasksTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  private Path emptyJar(final String name) throws IOException {
    final Path jar = dir.resolve(name);
    try (OutputStream out = Files.newOutputStream(jar);
        JarOutputStream empty = new JarOutputStream(out)) {
      empty.finish();
      return jar;
    }
  }

  @Test
  void anInSyncProjectPassesAndTheEngineWritesTheReports() {
    final Project project = refunds(dir);

    lint(project).lint();
    verify(project).verify();

    assertThat(dir.resolve("build/testotter/lint/lint.json")).exists();
    assertThat(lint(project).getReport().get().getAsFile())
        .isEqualTo(dir.resolve("build/testotter/lint/lint.json").toFile());
    assertThat(verify(project).getReport().get().getAsFile())
        .isEqualTo(dir.resolve("build/testotter/verify/verify.json").toFile())
        .exists();
  }

  @Test
  void aFailingVerdictFailsWithTheGradleFixes() {
    final Project project = refunds(dir);
    final String test = "src/testotterTest/java/com/acme/RefundSpecTest.java";
    write(
        dir.resolve(test), read(dir.resolve(test)).replace("(\"10.00\"), 10)", "(\"10.00\"), 11)"));

    assertThatThrownBy(() -> verify(project).verify())
        .isInstanceOf(TestotterVerificationException.class)
        .hasMessageStartingWith("Testotter: 1 problem, 1 warning\n")
        .hasMessageContaining("then ./gradlew testotterGenerate")
        .hasMessageNotContaining("testotter generate");
  }

  @Test
  void anUnparseableSpecFailsVerifyAndLint() {
    final Project project = refunds(dir);
    write(dir.resolve("specs/broken.md"), "---\ntestotter: [\n---\n# Broken\n");

    assertThatThrownBy(() -> verify(project).verify())
        .isInstanceOf(TestotterVerificationException.class)
        .hasMessageEndingWith(
            "  invalid specification specs/broken.md; ./gradlew testotterLint shows the errors");
    assertThatThrownBy(() -> lint(project).lint())
        .isInstanceOf(TestotterVerificationException.class)
        .hasMessageContaining("specs/broken.md:")
        .hasMessageContaining(" error TOL013 ")
        .hasMessageEndingWith("Testotter lint: 1 error(s), 0 warning(s)");
  }

  @Test
  void lintWarningsDoNotFail() {
    final Project project = refunds(dir);
    write(
        dir.resolve("specs/timing.md"),
        """
        ---
        testotter: 1
        level: unit
        subject: com.acme.RefundService
        ---
        # Timing

        ## TIMING-001 Fast refund
        - When a refund is requested
        - Then the refund is paid quickly
        """);

    lint(project).lint();

    assertThat(TestotterLintTask.text(lintResult(project))).contains(" warn ");
  }

  private static LintResult lintResult(final Project project) {
    return lint(project).run(engine -> engine.lint(new LintOptions(false)));
  }

  @Test
  void anInvalidConfigurationFailsWithCodeAndHint() {
    final Project project = refunds(dir);
    write(dir.resolve("testotter.yaml"), "testotter: 1\nunknown: 1\n");

    // Resolving testotterSteering evaluates the configuration first.
    assertThatThrownBy(() -> verify(project).verify())
        .hasStackTraceContaining("[TOE-601]")
        .hasStackTraceContaining("\nhint: ");
  }

  @Test
  void steeringPacksAndExtensionJarsAreUsed() throws IOException {
    final Project project = refunds(dir);
    project.getDependencies().add("testotterSteering", project.files(emptyJar("pack.jar")));
    project.getDependencies().add("testotterExtensions", project.files(emptyJar("ext.jar")));

    // An empty pack changes the steering hash of no clause; the project stays in sync.
    verify(project).verify();

    assertThat(verify(project).getSteeringPacks().getFiles())
        .containsExactly(dir.resolve("pack.jar").toFile());
  }

  @Test
  void theDslReachesTheEngine() {
    final Project project = refunds(dir);
    dsl(project).getVerify().getOrphans().getFailOnNew().set(true);

    verify(project).verify();

    assertThat(verify(project).getConfiguration().get())
        .contains("verify.orphans.failOnNew = true  # gradle\n");
  }
}
