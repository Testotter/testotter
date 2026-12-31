package io.github.testotter.gradle;

import static io.github.testotter.gradle.PluginFixtures.dsl;
import static io.github.testotter.gradle.PluginFixtures.project;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.nio.file.Path;
import java.util.List;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.artifacts.Dependency;
import org.gradle.api.tasks.UntrackedTask;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code testotterGenerate}: wiring, options and the worker (LLD §16.2, §16.4, §16.5). */
class GenerateTaskTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  static TestotterGenerateTask generate(final Project project) {
    return (TestotterGenerateTask)
        project.getTasks().getByName(TestotterGenerateTasks.GENERATE_TASK);
  }

  @Test
  void isAnUntrackedVerificationTaskOverTheGeneratorClassPath() {
    final Project project = project(dir);
    final TestotterGenerateTask task = generate(project);

    assertThat(task.getGroup()).isEqualTo("verification");
    assertThat(TestotterGenerateTask.class.getAnnotation(UntrackedTask.class)).isNotNull();
    assertThat(task.getGeneratorClasspath().getFrom())
        .contains(project.getConfigurations().getByName("testotterGenerator"));
    assertThat(task.getCompileClasspath().getFrom())
        .contains(project.getConfigurations().getByName("testotterTestCompileClasspath"));
    assertThat(task.getTestRuntimeClasspath().getFrom())
        .contains(project.getConfigurations().getByName("testotterTestRuntimeClasspath"));
    assertThat(task.getIntegrationCompileClasspath().getFrom())
        .contains(project.getConfigurations().getByName("testotterIntegrationTestCompileClasspath"))
        .doesNotContain(project.getConfigurations().getByName("testotterTestCompileClasspath"));
    assertThat(task.getIntegrationRuntimeClasspath().getFrom())
        .contains(
            project.getConfigurations().getByName("testotterIntegrationTestRuntimeClasspath"));
    assertThat(task.getJavaLauncher().get().getMetadata().getLanguageVersion().asInt())
        .isGreaterThanOrEqualTo(TestotterGenerateTask.MINIMUM_JAVA);
  }

  @Test
  void theTasksThatReadManagedTestsRunAfterIt() {
    final Project project = project(dir);

    for (final String name :
        List.of(
            "compileTestotterTestJava",
            "compileTestotterIntegrationTestJava",
            "testotterLint",
            "testotterVerify",
            "testotterCoverage",
            "testotterBaseline",
            "testotterImpact",
            "testotterLock")) {
      final Task task = project.getTasks().getByName(name);
      assertThat(task.getMustRunAfter().getDependencies(task))
          .as(name)
          .extracting(Task::getName)
          .contains("testotterGenerate");
    }
  }

  @Test
  void theGeneratorHasTheGenerationModulesAndTheConfiguredAdapter() {
    final Project project = project(dir);
    dsl(project).getAgent().getGenerate().getAdapter().set("scripted");
    final String version = PluginVersions.load().testotter();

    assertThat(project.getConfigurations().getByName("testotterGenerator").getDependencies())
        .extracting(Dependency::getGroup, Dependency::getName, Dependency::getVersion)
        .containsExactly(
            tuple("io.github.testotter", "testotter-generate", version),
            tuple("io.github.testotter", "testotter-agent-scripted", version),
            tuple("io.github.testotter", "testotter-credentials-aws", version));
  }

  @Test
  void theOptionsBecomeTheParameters() {
    final Project project = project(dir);
    final TestotterGenerateTask task = generate(project);
    task.getSpecs().addAll("./specs/../specs/refund.md", "specs/other.md");
    task.getClauses().add("REFUND-001");
    task.getStrict().set(true);
    final GenerateWork.Parameters parameters =
        project.getObjects().newInstance(GenerateWork.Parameters.class);

    task.parameters(parameters, task.specs(), task.clauses());

    assertThat(parameters.getSpecs().get()).containsExactly("specs/refund.md", "specs/other.md");
    assertThat(parameters.getClauses().get()).containsExactly("REFUND-001");
    assertThat(parameters.getStrict().get()).isTrue();
    assertThat(parameters.getForce().get()).isFalse();
    assertThat(parameters.getTdd().get()).isFalse();
    assertThat(parameters.getPlan().get()).isFalse();
    assertThat(parameters.getDebugPrompts().get()).isFalse();
    assertThat(parameters.getProjectDir().get().getAsFile().toPath()).isEqualTo(dir);
    assertThat(parameters.getOutputDir().get().getAsFile().toPath())
        .isEqualTo(dir.resolve("build/testotter"));
  }

  @Test
  void theOptionsAreChecked() {
    final TestotterGenerateTask task = generate(project(dir));

    task.getSpecs().add("../other/spec.md");
    assertThatThrownBy(task::specs)
        .isInstanceOf(InvalidUserDataException.class)
        .hasMessage("--spec ../other/spec.md is outside the project directory");
    task.getClauses().add("refund-1");
    assertThatThrownBy(task::clauses)
        .isInstanceOf(InvalidUserDataException.class)
        .hasMessageStartingWith("--clause: invalid clause ID 'refund-1'");
  }
}
