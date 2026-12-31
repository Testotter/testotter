package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The managed integration tests of {@code examples/payments-integration} against LocalStack in a
 * container (plan T10.5). Needs Docker, so it runs only in {@code examplesDockerTest} (CI job
 * "Examples (Docker)"), never in {@code functionalTest}.
 */
@Tag("docker")
class PaymentsIntegrationDockerTest {

  @TempDir Path dir;

  @Test
  void theManagedIntegrationTestsPassAgainstLocalStack() {
    final Path project = ExampleProjects.copy(ExamplesFunctionalTest.INTEGRATION, dir);

    final BuildResult result =
        ExampleProjects.runner(project, "testotterIntegrationTest", "testotterCoverage").build();

    assertThat(result.task(":testotterIntegrationTest").getOutcome())
        .isEqualTo(TaskOutcome.SUCCESS);
    assertThat(result.getOutput()).contains("Testotter coverage: 2 clause(s)");
    assertThat(FunctionalProjects.read(project.resolve("build/testotter/coverage/coverage.json")))
        .contains("PAYINT-001")
        .contains("PAYINT-002");
  }
}
