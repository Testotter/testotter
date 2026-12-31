package io.github.testotter.gradle;

import static io.github.testotter.gradle.PluginFixtures.read;
import static io.github.testotter.gradle.PluginFixtures.refunds;
import static io.github.testotter.gradle.PluginFixtures.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Stream;
import javax.tools.ToolProvider;
import org.gradle.api.GradleException;
import org.gradle.api.Project;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The work of {@code testotterGenerate} in process (LLD §16.5, §25.3), with the scripted agent and
 * the generation modules on the test class path, as {@code testotterGenerator} puts them on the
 * worker's (plan T9.9).
 */
class GenerateRunTest {

  private static final String CLASS = "src/testotterTest/java/com/acme/RefundServiceSpecTest.java";
  private static final String SUMMARY =
      "Testotter generate: 2 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked; 150 tokens,"
          + " $0.01";

  @TempDir Path dir;

  private final List<String> report = new ArrayList<>();
  private final List<String> warnings = new ArrayList<>();
  private Project project;

  @BeforeEach
  void project() throws IOException {
    dir = PluginFixtures.real(dir);
    project = refunds(dir);
    Files.delete(dir.resolve("src/testotterTest/java/com/acme/RefundSpecTest.java"));
    Files.delete(dir.resolve("testotter/locks/specs/refund.md.lock.json"));
  }

  /** Copies a scripted answer and its configuration, {@code generate/<name>}, into the project. */
  private void scripted(final String name) {
    try {
      final Path from = Path.of(GenerateRunTest.class.getResource("/generate/" + name).toURI());
      try (Stream<Path> files = Files.walk(from)) {
        for (final Path file : files.filter(Files::isRegularFile).toList()) {
          PluginFixtures.write(dir.resolve(from.relativize(file).toString()), read(file));
        }
      }
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    } catch (URISyntaxException e) {
      throw new IllegalStateException(e);
    }
  }

  /** The parameters the task passes, with the class paths of the generated tests. */
  private GenerateWork.Parameters parameters(final List<String> specs, final List<String> clauses) {
    final TestotterGenerateTask task = GenerateTaskTest.generate(project);
    final GenerateWork.Parameters parameters =
        project.getObjects().newInstance(GenerateWork.Parameters.class);
    task.parameters(parameters, specs, clauses);
    final List<Object> classpath = new ArrayList<>(List.of(mainClasses()));
    classpath.addAll(
        Arrays.asList(
            System.getProperty("testotter.generatedTestClasspath").split(File.pathSeparator)));
    parameters.getCompileClasspath().setFrom(classpath);
    parameters.getTestRuntimeClasspath().setFrom(classpath);
    parameters.getIntegrationCompileClasspath().setFrom(classpath);
    parameters.getIntegrationRuntimeClasspath().setFrom(classpath);
    return parameters;
  }

  private Path mainClasses() {
    final Path classes = dir.resolve("build/main-classes");
    final int status =
        ToolProvider.getSystemJavaCompiler()
            .run(
                null,
                null,
                null,
                "-d",
                classes.toString(),
                dir.resolve("src/main/java/com/acme/RefundService.java").toString());
    assertThat(status).isZero();
    return classes;
  }

  private void run(final GenerateWork.Parameters parameters) {
    GenerateRun.run(parameters, report::add, warnings::add);
  }

  @Test
  void generatesTheManagedClassAndLockThatVerifyAccepts() {
    scripted("good");

    run(parameters(List.of(), List.of()));
    verify(project).verify();

    assertThat(report)
        .containsExactly(
            "ACCEPTED specs/refund.md REFUND-001\nACCEPTED specs/refund.md REFUND-002\n" + SUMMARY);
    assertThat(warnings).isEmpty();
    assertThat(read(dir.resolve(CLASS))).contains("class RefundServiceSpecTest");
    assertThat(read(dir.resolve("testotter/locks/specs/refund.md.lock.json")))
        .contains("\"agent\": \"scripted\"");
    assertThat(dir.resolve("build/testotter/generate/report.json")).exists();
  }

  @Test
  void onlyAStrictRunFailsOnAnAmbiguousClause() {
    scripted("ambiguous");
    final GenerateWork.Parameters lenient = parameters(List.of(), List.of());

    run(lenient);
    final GenerateWork.Parameters strict = parameters(List.of(), List.of());
    strict.getStrict().set(true);

    assertThat(report.getFirst()).startsWith("AMBIGUOUS specs/refund.md REFUND-001");
    assertThatThrownBy(() -> run(strict))
        .isInstanceOf(TestotterVerificationException.class)
        .hasMessageStartingWith("AMBIGUOUS specs/refund.md REFUND-001")
        .hasMessageEndingWith(
            "0 accepted, 2 ambiguous, 0 failed, 0 skipped, 0 blocked; 150" + " tokens, $0.01");
    assertThat(dir.resolve(CLASS)).doesNotExist();
  }

  @Test
  void aPlanWritesOnlyTheReportAndThePrompts() {
    scripted("good");
    final GenerateWork.Parameters parameters =
        parameters(List.of("specs/refund.md"), List.of("REFUND-001"));
    parameters.getPlan().set(true);
    parameters.getDebugPrompts().set(true);
    parameters.getForce().set(true);
    parameters.getTdd().set(true);

    run(parameters);

    assertThat(report.getFirst()).startsWith("SKIPPED specs/refund.md REFUND-001: dry run");
    assertThat(dir.resolve(CLASS)).doesNotExist();
    assertThat(dir.resolve("build/testotter/generate/report.md")).exists();
    assertThat(dir.resolve("build/testotter/generate/prompts")).isDirectory();
  }

  @Test
  void anEngineErrorFailsWithItsCodeAndHint() {
    final GenerateWork.Parameters parameters = parameters(List.of(), List.of());

    assertThatThrownBy(() -> run(parameters))
        .isInstanceOf(GradleException.class)
        .hasMessageContaining("[TOE-904]")
        .hasMessageContaining("\nhint: ");
  }

  @Test
  void withoutAGenerationServiceGenerationIsNotAvailable() throws IOException {
    try (URLClassLoader empty = new URLClassLoader(new URL[0], null)) {
      assertThatThrownBy(() -> GenerateRun.service(empty))
          .isInstanceOfSatisfying(
              TestotterException.class,
              e -> assertThat(e.code()).isEqualTo(GenerateRun.UNAVAILABLE))
          .hasMessage(
              "generation is not available: no generation service on the testotterGenerator"
                  + " class path");
    }
  }
}
