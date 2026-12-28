package io.github.testotter.generate.orchestrate;

import static io.github.testotter.generate.orchestrate.Answers.BOTH;
import static io.github.testotter.generate.orchestrate.Answers.SPEC;
import static io.github.testotter.generate.orchestrate.Answers.okAnswer;
import static io.github.testotter.generate.orchestrate.Answers.source;
import static io.github.testotter.generate.orchestrate.Results.detail;
import static io.github.testotter.generate.orchestrate.Results.statuses;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Level;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.PromptTemplate;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** CLI agents and integration specs in the loop (plan T9.6, LLD §10.3, §10.5). */
class AgentsAndLevelsTest {

  private final CliAgent cli = new CliAgent();

  @TempDir Path dir;

  @Test
  void aCliAgentGetsAnEmptyWorkDirectoryAndAnswersInAFile() {
    final LoopFixture fixture = new LoopFixture(dir);
    fixture.factories.add(cli);
    fixture.config.put("agent.generate.adapter", "cli");

    final OrchestrationResult result = fixture.run();

    assertThat(statuses(result)).containsOnly("REFUND-001 ACCEPTED", "REFUND-002 ACCEPTED");
    final AgentRequest request = cli.requests.get(0);
    assertThat(request.workDir()).isEqualTo(dir.resolve("build/testotter/generate/work"));
    assertThat(request.expectedOutputFile()).isEqualTo(request.workDir().resolve("answer.json"));
    assertThat(request.systemPrompt()).contains("to the file `answer.json`");
    assertThat(cli.emptyWorkDirs).containsExactly(true);
    assertThat(request.workDir()).doesNotExist();
  }

  @Test
  void integrationTestsAreCompiledButRunOnlyWithRunIntegration() {
    final String red = integration(".isEqualByComparingTo(\"99\")");
    final LoopFixture notRun = integration(new LoopFixture(dir.resolve("a"))).script(BOTH, 1, red);
    final LoopFixture run = integration(new LoopFixture(dir.resolve("b"))).script(BOTH, 1, red);
    run.config.put("generate.runIntegration", "true");

    final OrchestrationResult accepted = notRun.run();
    final OrchestrationResult failed = run.run();

    assertThat(statuses(accepted)).containsOnly("REFUND-001 ACCEPTED", "REFUND-002 ACCEPTED");
    assertThat(detail(accepted, 0))
        .isEqualTo("compiled, not run (generate.runIntegration is false)");
    assertThat(accepted.units().get(0).accepted().orElseThrow().ran()).isFalse();
    assertThat(accepted.units().get(0).accepted().orElseThrow().file().file())
        .isEqualTo(Path.of("src/testotterIntegrationTest/java/com/acme/RefundSpecTest.java"));
    assertThat(statuses(failed)).containsOnly("REFUND-001 FAILED", "REFUND-002 FAILED");
  }

  /**
   * The refund spec as an integration spec over a {@code refunds} driver. The integration template
   * is released with T10.2, so the adapter answers with the unit template's text.
   */
  private static LoopFixture integration(final LoopFixture fixture) {
    final LanguageAdapter java = fixture.language;
    fixture.language =
        (LanguageAdapter)
            Proxy.newProxyInstance(
                Thread.currentThread().getContextClassLoader(),
                new Class<?>[] {LanguageAdapter.class},
                (proxy, method, args) -> {
                  if ("promptTemplate".equals(method.getName()) && args[0] == Level.INTEGRATION) {
                    return new PromptTemplate(
                        "junit-integration@test", java.promptTemplate(Level.UNIT).text());
                  }
                  try {
                    return method.invoke(java, args);
                  } catch (InvocationTargetException e) {
                    throw e.getCause();
                  }
                });
    fixture.edit(
        SPEC,
        "level: unit\nsubject: com.acme.RefundService",
        "level: integration\ndriver: refunds");
    fixture.write(
        "src/testotterSupport/java/com/acme/support/RefundDriver.java",
        """
        package com.acme.support;

        import com.acme.RefundService;
        import io.github.testotter.junit.TestotterDriver;
        import java.math.BigDecimal;

        /** Drives refunds. */
        @TestotterDriver("refunds")
        public final class RefundDriver {
          private RefundDriver() {}

          /** Refunds an amount paid some days ago. */
          public static BigDecimal refund(String amount, int days) {
            return new RefundService(30).refund(new BigDecimal(amount), days);
          }
        }
        """);
    return fixture;
  }

  /** An integration answer whose tests both end with {@code assertion}. */
  private static String integration(final String assertion) {
    final String body = "assertThat(RefundDriver.refund(\"10.00\", 10))" + assertion + ";";
    return okAnswer(
        source(body, body)
            .replace("import com.acme.support.Orders;", "import com.acme.support.RefundDriver;")
            .replace("import java.math.BigDecimal;\n", "")
            .replace("  private final RefundService service = new RefundService(30);\n\n", ""));
  }
}
