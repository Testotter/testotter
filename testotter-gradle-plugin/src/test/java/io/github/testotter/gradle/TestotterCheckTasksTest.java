package io.github.testotter.gradle;

import static io.github.testotter.gradle.PluginFixtures.dsl;
import static io.github.testotter.gradle.PluginFixtures.project;
import static io.github.testotter.gradle.PluginFixtures.verify;
import static io.github.testotter.gradle.PluginFixtures.write;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.io.File;
import java.nio.file.Path;
import java.util.List;
import org.gradle.api.Project;
import org.gradle.api.Task;
import org.gradle.api.artifacts.Dependency;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Registration and inputs of {@code testotterLint} and {@code testotterVerify} (LLD §16.4). */
class TestotterCheckTasksTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  /** The sources of {@code testotterVerify}, relative to the project with {@code /}. */
  static List<String> sources(final Project project, final Path dir) {
    return verify(project).getSources().getFiles().stream()
        .map(file -> dir.relativize(file.toPath()).toString().replace(File.separatorChar, '/'))
        .sorted()
        .toList();
  }

  @Test
  void checkDependsOnLintAndVerify() {
    final Project project = project(dir);

    final Task check = project.getTasks().getByName("check");

    assertThat(check.getTaskDependencies().getDependencies(check))
        .extracting(Task::getName)
        .contains("testotterLint", "testotterVerify");
    assertThat(verify(project).getGroup()).isEqualTo("verification");
  }

  @Test
  void theSourcesAreTheFilesTheEngineReads() {
    final Project project = project(dir);
    List.of(
            "specs/a.md",
            "testotter/steering/s.md",
            "testotter/locks/specs/a.md.lock.json",
            "testotter/baseline.json",
            "src/main/java/A.java",
            "src/testotterSupport/java/S.java",
            "src/testotterTest/java/T.java",
            "src/testotterIntegrationTest/java/I.java",
            "src/test/java/H.java",
            "README.md",
            "build/testotter/verify/verify.json",
            "testotter/other.txt")
        .forEach(file -> write(dir.resolve(file), "x\n"));

    assertThat(sources(project, dir))
        .containsExactly(
            "specs/a.md",
            "src/main/java/A.java",
            "src/test/java/H.java",
            "src/testotterIntegrationTest/java/I.java",
            "src/testotterSupport/java/S.java",
            "src/testotterTest/java/T.java",
            "testotter/baseline.json",
            "testotter/locks/specs/a.md.lock.json",
            "testotter/steering/s.md");
  }

  @Test
  void steeringPackCoordinatesAreDependencies() {
    final Project project = project(dir);
    dsl(project).getSteering().getPacks().add("org.acme:steering:1.0");

    assertThat(project.getConfigurations().getByName("testotterSteering").getDependencies())
        .extracting(Dependency::getGroup, Dependency::getName, Dependency::getVersion)
        .containsExactly(tuple("org.acme", "steering", "1.0"));
  }
}
