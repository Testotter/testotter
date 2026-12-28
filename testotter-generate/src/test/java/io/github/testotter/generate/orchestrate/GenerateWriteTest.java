package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.GOOD;
import static io.github.testotter.generate.orchestrate.Answers.TEST_CLASS;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static io.github.testotter.generate.orchestrate.Runs.generate;
import static io.github.testotter.generate.orchestrate.Runs.lock;
import static io.github.testotter.generate.orchestrate.Runs.managed;
import static io.github.testotter.generate.orchestrate.Runs.plan;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerateResult;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Writing accepted classes and their lock entries (plan T9.7, LLD §10.6, §11.1). */
class GenerateWriteTest {

  @TempDir Path dir;

  @Test
  void anAcceptedUnitIsWrittenAndLockedWithProvenance() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses())
        .extracting(ClauseResult::status)
        .containsExactly(ClauseStatus.ACCEPTED, ClauseStatus.ACCEPTED);
    assertThat(managed(fixture)).contains(GOOD);
    final LockFile lock = lock(fixture).orElseThrow();
    assertThat(lock.testClass()).isEqualTo(TEST_CLASS);
    assertThat(lock.fixtureHash()).startsWith("sha256:");
    final LockEntry entry = lock.clauses().get(new ClauseId("REFUND-001"));
    assertThat(entry.test()).isEqualTo(TEST_CLASS + "#fullRefundInsideTheWindow");
    assertThat(entry.assertedThenSteps()).containsExactly(2);
    assertThat(entry.previousIds()).isEmpty();
    assertThat(entry.review()).isEmpty();
    final Provenance provenance = entry.provenance();
    assertThat(provenance.agent()).isEqualTo("scripted");
    assertThat(provenance.model()).isEqualTo("scripted-model");
    assertThat(provenance.templateId()).isEqualTo("junit-unit@1");
    assertThat(provenance.contextBodies()).isFalse();
    assertThat(provenance.generatedAt()).isEqualTo(Instant.parse("2026-12-28T10:00:00Z"));
    assertThat(provenance.testotterVersion()).isEqualTo("0.2.0-test");
    assertThat(plan(fixture).units()).isEmpty();
  }

  @Test
  void anAmbiguousUnitWritesNothing() {
    final LoopFixture fixture =
        new LoopFixture(dir)
            .script(
                BOTH,
                1,
                "{\"status\": \"ambiguous\", \"questions\": [{\"clause\": \"REFUND-002\","
                    + " \"question\": \"Is day 31 inside?\"}]}");

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses())
        .extracting(ClauseResult::status)
        .containsOnly(ClauseStatus.AMBIGUOUS);
    assertThat(managed(fixture)).isEmpty();
    assertThat(lock(fixture)).isEmpty();
    assertThat(fixture.read("build/testotter/generate/report.md"))
        .contains("- Question: Is day 31 inside?");
  }

  @Test
  void aDryRunWritesOnlyTheReport() {
    final LoopFixture fixture = new LoopFixture(dir);

    final GenerateResult result = generate(fixture, Answers.request(false, true));

    assertThat(result.clauses())
        .extracting(clause -> clause.detail().orElseThrow())
        .containsOnly("dry run");
    assertThat(managed(fixture)).isEmpty();
    assertThat(lock(fixture)).isEmpty();
    assertThat(result.report().json()).contains("\"dryRun\" : true");
    assertThat(fixture.read("build/testotter/generate/report.md"))
        .contains("Dry run: no agent was called and no file was written.");
    assertThat(fixture.agents.requests).isEmpty();
  }

  @Test
  void aFailedUnitWritesNothing() {
    final LoopFixture fixture =
        new LoopFixture(dir)
            .script(BOTH, 1, "{\"status\": \"cannot_implement\", \"notes\": \"no\"}");

    final GenerateResult result = generate(fixture);

    assertThat(result.clauses()).extracting(ClauseResult::status).containsOnly(ClauseStatus.FAILED);
    assertThat(managed(fixture)).isEmpty();
    assertThat(result.clauses()).hasSize(List.of("REFUND-001", "REFUND-002").size());
  }
}
