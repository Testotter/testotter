package io.github.testotter.gradle;

import static io.github.testotter.gradle.PluginFixtures.dsl;
import static io.github.testotter.gradle.PluginFixtures.lint;
import static io.github.testotter.gradle.PluginFixtures.project;
import static io.github.testotter.gradle.PluginFixtures.read;
import static io.github.testotter.gradle.PluginFixtures.refunds;
import static io.github.testotter.gradle.PluginFixtures.verify;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.gradle.api.GradleException;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.Project;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code testotterVerify}: the evaluation date (LLD §5.5, §16.4), warnings and engine errors. */
class VerifyTaskTest {

  @TempDir Path dir;

  @BeforeEach
  void realPath() {
    dir = PluginFixtures.real(dir);
  }

  @Test
  void theEvaluationDateIsAnInputOnlyWithPending() {
    final Project project = project(dir);

    assertThat(verify(project).getEvaluationDate().isPresent()).isFalse();
    assertThat(verify(project).getEvaluationDay().get()).matches("\\d{4}-\\d{2}-\\d{2}");

    dsl(project).getVerify().getPending().getEnabled().set(true);

    assertThat(verify(project).getEvaluationDate().get())
        .isEqualTo(verify(project).getEvaluationDay().get());
  }

  @Test
  void theEvaluationDayIsAnIsoDate() {
    assertThat(TestotterDatedTask.day("2027-01-31")).isEqualTo(LocalDate.of(2027, 1, 31));
    assertThatThrownBy(() -> TestotterDatedTask.day("31.01.2027"))
        .isInstanceOf(InvalidUserDataException.class)
        .hasMessage(
            "testotter.evaluationDate must be an ISO date such as 2027-01-31, not 31.01.2027");
  }

  @Test
  void theClockShowsTheEvaluationDayAtTheCurrentTime() {
    final Clock system = Clock.fixed(Instant.parse("2026-12-27T15:30:00Z"), ZoneOffset.UTC);

    final Clock clock = TestotterDatedTask.on(LocalDate.of(2027, 2, 1), system);

    assertThat(clock.instant()).isEqualTo(Instant.parse("2027-02-01T15:30:00Z"));
  }

  @Test
  void verifyUsesTheEvaluationDayOfTheProperty() {
    final Project project = refunds(dir);
    verify(project).getEvaluationDay().set("2030-05-01");

    assertThat(LocalDate.now(verify(project).clock())).isEqualTo(LocalDate.of(2030, 5, 1));
    assertThat(lint(project).clock().getZone()).isEqualTo(ZoneOffset.UTC);
  }

  @Test
  void anEngineErrorFailsWithCodeAndHint() {
    final Project project = refunds(dir);
    dsl(project).getLanguage().set("cobol");

    assertThatThrownBy(() -> verify(project).verify())
        .isInstanceOf(GradleException.class)
        .hasMessageContaining("cobol")
        .hasMessageContaining("\nhint: ");
  }

  @Test
  void aProjectWithoutWarningsPassesQuietly() throws IOException {
    final Project project = refunds(dir);
    Files.delete(dir.resolve("src/test/java/com/acme/LegacyRefundTest.java"));
    Files.delete(dir.resolve("testotter/baseline.json"));

    verify(project).verify();
    verify(project).warn("a sink failed");

    assertThat(read(dir.resolve("build/testotter/verify/verify.json")))
        .contains("\"warnings\" : { }");
  }
}
