package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;
import org.gradle.api.GradleException;
import org.gradle.api.InvalidUserDataException;
import org.gradle.workers.WorkerExecutionException;
import org.junit.jupiter.api.Test;

/** The worker of {@code testotterGenerate}: its class path, JVM and failures (LLD §16.5). */
class GenerateWorkerTest {

  @Test
  void onlyABuiltInAdapterIsAdded() {
    assertThat(GeneratorDependencies.of(Optional.of("claude-code"), "1.0"))
        .containsExactly(
            "io.github.testotter:testotter-generate:1.0",
            "io.github.testotter:testotter-agent-claude-code:1.0",
            "io.github.testotter:testotter-credentials-aws:1.0");
    assertThat(GeneratorDependencies.of(Optional.of("acme-agent"), "1.0"))
        .containsExactly(
            "io.github.testotter:testotter-generate:1.0",
            "io.github.testotter:testotter-credentials-aws:1.0");
    assertThat(GeneratorDependencies.of(Optional.empty(), "1.0")).hasSize(2);
  }

  @Test
  void theWorkerNeedsJava21() {
    TestotterGenerateTask.checkJava(21);

    assertThatThrownBy(() -> TestotterGenerateTask.checkJava(17))
        .isInstanceOf(InvalidUserDataException.class)
        .hasMessage(
            "testotterGenerate runs on the project's Java toolchain, which is Java 17; it needs"
                + " Java 21 or newer");
  }

  @Test
  void aFailureOfTheWorkIsTheTasksFailure() {
    final GradleException cause = new TestotterVerificationException("report");
    final WorkerExecutionException wrapped =
        new WorkerExecutionException("A failure occurred", List.of(cause));
    final WorkerExecutionException checked =
        new WorkerExecutionException("A failure occurred", List.of(new Exception("checked")));

    final WorkerExecutionException twice =
        new WorkerExecutionException(
            "await", List.of(new WorkerExecutionException("item", List.of(cause))));
    final WorkerExecutionException empty = new WorkerExecutionException("no cause", List.of());

    assertThat(TestotterGenerateTask.unwrap(wrapped)).isSameAs(cause);
    assertThat(TestotterGenerateTask.unwrap(twice)).isSameAs(cause);
    assertThat(TestotterGenerateTask.unwrap(empty)).isSameAs(empty);
    assertThat(TestotterGenerateTask.unwrap(checked)).isSameAs(checked);
  }

  @Test
  void theWorkerHasTheFormatterFlagsOfTheBuild() {
    assertThat(String.join(" ", FormatterFlags.JVM_ARGS))
        .isEqualTo(System.getProperty("testotter.formatterExports"));
  }
}
