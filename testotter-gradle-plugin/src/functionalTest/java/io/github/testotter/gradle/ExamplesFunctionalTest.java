package io.github.testotter.gradle;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import org.gradle.testkit.runner.BuildResult;
import org.gradle.testkit.runner.TaskOutcome;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code examples/payments-unit} and {@code examples/payments-integration} as a user builds them
 * (plan T10.5): {@code check} passes on the committed tests and locks; without them, {@code
 * testotterGenerate} with the scripted agent writes the same tests again, after a rejected first
 * attempt, and {@code check} passes again. The managed integration tests need Docker and run in
 * {@code PaymentsIntegrationDockerTest}.
 */
class ExamplesFunctionalTest {

  static final String UNIT = "payments-unit";
  static final String INTEGRATION = "payments-integration";
  private static final String UNIT_CLASS =
      "src/testotterTest/java/com/acme/payments/RefundPolicySpecTest.java";
  private static final String UNIT_LOCK = "testotter/locks/specs/refund-policy.md.lock.json";
  private static final String INTEGRATION_CLASS =
      "src/testotterIntegrationTest/java/com/acme/payments/integ/PaymentCaptureSpecTest.java";
  private static final String INTEGRATION_LOCK =
      "testotter/locks/specs/payment-capture.md.lock.json";
  private static final String SECOND_PROMPT = "build/testotter/generate/prompts/specs/";

  @TempDir Path dir;

  @Test
  void paymentsUnitChecksThenRegeneratesItsTestWithTheAcmeExtension() throws IOException {
    final Path project = ExampleProjects.copy(UNIT, dir);

    final BuildResult committed = ExampleProjects.runner(project, "check").build();
    Files.delete(project.resolve(UNIT_CLASS));
    Files.delete(project.resolve(UNIT_LOCK));
    final BuildResult generated =
        ExampleProjects.runner(project, "testotterGenerate", "--debug-prompts").build();
    final BuildResult checked = ExampleProjects.runner(project, "check").build();

    assertThat(committed.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(committed.getOutput()).contains("Testotter coverage: 4 clause(s)");
    assertThat(generated.getOutput())
        .contains("Testotter generate: 4 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked");
    assertThat(FunctionalProjects.read(project.resolve(UNIT_CLASS)))
        .isEqualTo(ExampleProjects.committed(UNIT, UNIT_CLASS));
    final Path prompts = project.resolve(SECOND_PROMPT + "refund-policy.md");
    assertThat(FunctionalProjects.read(prompts.resolve("2.user.md")))
        .contains("X-ACME-001 (line 24): the test names the Acme internal host wiki.acme.internal");
    assertThat(FunctionalProjects.read(prompts.resolve("1.user.md")))
        .contains("reference customer for support: [REDACTED]")
        .contains("## Acme test conventions")
        .contains("## Payments conventions");
    assertThat(FunctionalProjects.read(project.resolve("build/acme-audit/audit.tsv")))
        .contains("\tretry\tscripted\tacme-approved-model\t")
        .contains("\taccepted\tscripted\tacme-approved-model\t");
    assertThat(checked.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    // The regenerated class equals the one the first check ran, so the tests are up to date.
    assertThat(committed.task(":testotterTest").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(checked.task(":testotterTest").getOutcome()).isEqualTo(TaskOutcome.UP_TO_DATE);
  }

  @Test
  void paymentsIntegrationChecksThenRegeneratesItsTestOnTheIntegrationClassPath()
      throws IOException {
    final Path project = ExampleProjects.copy(INTEGRATION, dir);

    final BuildResult committed = ExampleProjects.runner(project, "check").build();
    Files.delete(project.resolve(INTEGRATION_CLASS));
    Files.delete(project.resolve(INTEGRATION_LOCK));
    final BuildResult generated =
        ExampleProjects.runner(project, "testotterGenerate", "--debug-prompts").build();
    final BuildResult checked = ExampleProjects.runner(project, "check").build();

    assertThat(committed.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
    assertThat(generated.getOutput())
        .contains(
            "ACCEPTED specs/payment-capture.md PAYINT-001: compiled, not run"
                + " (generate.runIntegration is false)")
        .contains("Testotter generate: 2 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked");
    assertThat(FunctionalProjects.read(project.resolve(INTEGRATION_CLASS)))
        .isEqualTo(ExampleProjects.committed(INTEGRATION, INTEGRATION_CLASS));
    assertThat(
            FunctionalProjects.read(
                project.resolve(SECOND_PROMPT + "payment-capture.md/2.user.md")))
        .contains(
            "G012 (line 11): steering rule aws-integration.no-direct-sdk forbids the import"
                + " software.amazon.awssdk.services.sqs.SqsClient");
    assertThat(checked.task(":testotterVerify").getOutcome()).isEqualTo(TaskOutcome.SUCCESS);
  }

  @Test
  void theExamplesPinTheVersionsOfTheVersionCatalog() {
    final String unit = ExampleProjects.committed(UNIT, "build.gradle.kts");
    final String integration = ExampleProjects.committed(INTEGRATION, "build.gradle.kts");
    final String assertj = "org.assertj:assertj-core:" + System.getProperty("testotter.assertj");

    assertThat(unit).contains(assertj);
    assertThat(integration)
        .contains(assertj)
        .contains("org.awaitility:awaitility:" + System.getProperty("testotter.awaitility"))
        .contains("software.amazon.awssdk:sqs:" + System.getProperty("testotter.awssdk"))
        .contains(
            "org.testcontainers:testcontainers-localstack:"
                + System.getProperty("testotter.testcontainers"));
  }
}
