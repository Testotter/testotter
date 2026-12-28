package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.GOOD;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static io.github.testotter.generate.orchestrate.Answers.source;
import static io.github.testotter.generate.orchestrate.Runs.generate;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerateResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** report.json, report.md and --debug-prompts (plan T9.7, LLD §10.7). */
class ReportAndPromptsTest {

  private static final String PROMPTS = "build/testotter/generate/prompts/specs/refund.md/";

  @TempDir Path dir;

  private static GenerateRequest debug(final boolean dryRun) {
    return new GenerateRequest(List.of(), List.of(), false, false, false, dryRun, true);
  }

  @Test
  void theReportListsEveryClauseWithItsAttemptsAndUsage() {
    final LoopFixture fixture =
        new LoopFixture(dir)
            .script(BOTH, 1, okAnswer(source("assertThat(1).isZero();", "x();")))
            .script(BOTH, 2, okAnswer(GOOD));

    final GenerateResult result = generate(fixture);

    assertThat(result.report().json())
        .startsWith("{\n  \"format\" : 1,\n  \"dryRun\" : false,\n  \"clauses\" : [ {\n")
        .contains("\"spec\" : \"specs/refund.md\"")
        .contains("\"clause\" : \"REFUND-001\"")
        .contains("\"status\" : \"ACCEPTED\"")
        .contains("\"detail\" : null")
        .contains("\"attempts\" : 2")
        .contains("\"inputTokens\" : 200")
        .contains("\"costUsd\" : \"0.02\"")
        .contains("\"agent\" : 2")
        .endsWith("}\n")
        .doesNotContain("\r");
    assertThat(fixture.read("build/testotter/generate/report.md"))
        .startsWith(
            """
            # Testotter generate

            2 accepted, 0 ambiguous, 0 failed, 0 skipped, 0 blocked; 300 tokens, $0.02

            | Spec | Clause | Status | Detail |
            |---|---|---|---|
            | specs/refund.md | REFUND-001 | ACCEPTED |  |
            """);
    assertThat(result.usage().inputTokens()).isEqualTo(200);
  }

  @Test
  void debugPromptsWritesEachAttemptsPromptAndResponse() {
    final LoopFixture fixture =
        new LoopFixture(dir)
            .script(BOTH, 1, okAnswer(source("assertThat(1).isZero();", "x();")))
            .script(BOTH, 2, okAnswer(GOOD));

    generate(fixture, debug(false));

    assertThat(fixture.read(PROMPTS + "1.system.md")).isNotBlank();
    assertThat(fixture.read(PROMPTS + "1.user.md")).contains("REFUND-001");
    assertThat(fixture.read(PROMPTS + "2.user.md")).contains("Feedback on your previous answer");
    assertThat(fixture.read(PROMPTS + "2.response.txt")).contains("\"status\":\"ok\"");
  }

  @Test
  void aDryRunWithDebugPromptsWritesTheFirstPromptOnly() {
    final LoopFixture fixture = new LoopFixture(dir);

    generate(fixture, debug(true));

    assertThat(fixture.read(PROMPTS + "1.user.md")).contains("REFUND-002");
    assertThat(dir.resolve(PROMPTS + "1.response.txt")).doesNotExist();
    assertThat(fixture.agents.requests).isEmpty();
  }

  @Test
  void nothingToGenerateIsReported() {
    final LoopFixture fixture = new LoopFixture(dir).script(BOTH, 1, okAnswer(GOOD));
    generate(fixture);

    final GenerateResult again = generate(fixture);

    assertThat(again.clauses()).isEmpty();
    assertThat(fixture.read("build/testotter/generate/report.md"))
        .endsWith("Nothing to generate.\n");
    assertThat(Files.exists(dir.resolve(PROMPTS))).isFalse();
  }
}
