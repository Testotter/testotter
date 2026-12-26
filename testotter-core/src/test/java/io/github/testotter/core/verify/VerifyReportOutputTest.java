package io.github.testotter.core.verify;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Console output and {@code verify.json} (LLD §12.4, HLD "Verifier", T4.2). */
class VerifyReportOutputTest {

  private static final LocalDate DAY = LocalDate.of(2027, 1, 15);

  private static String golden(final String name) throws IOException {
    try (InputStream in =
        VerifyReportOutputTest.class.getResourceAsStream("/golden/verify/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static VerifyReport judge(final VerifyResult result, final VerifyPolicy policy) {
    return VerifyReport.judge(result, policy, ReportFixture.at(DAY));
  }

  @Test
  void consoleOutputReproducesTheHldExample() throws IOException {
    final String text =
        new ConsoleReport(FixCommands.GRADLE)
            .format(judge(ReportFixture.hldExample(), VerifyPolicy.defaults()));

    assertThat(text).isEqualTo(golden("hld-example.txt"));
  }

  @Test
  void consoleOutputListsFailuresThenWarningsByState() throws IOException {
    final String text =
        new ConsoleReport(FixCommands.GRADLE)
            .format(judge(ReportFixture.everyState(), VerifyPolicy.defaults()));

    assertThat(text).isEqualTo(golden("console.txt"));
  }

  @Test
  void overriddenPassingStatesAndExpiredPendingAreExplained() throws IOException {
    final VerifyPolicy everything =
        VerifyPolicy.defaults()
            .with(VerifyState.IN_SYNC, Outcome.WARN)
            .with(VerifyState.EXEMPT, Outcome.WARN);
    final String text =
        new ConsoleReport(
                new FixCommands(
                    "testotter generate",
                    "testotter lock",
                    "testotter adopt",
                    "testotter baseline"))
            .format(
                VerifyReport.judge(
                    ReportFixture.everyState(),
                    everything,
                    ReportFixture.at(LocalDate.of(2027, 2, 1))));

    assertThat(text).isEqualTo(golden("console-cli.txt"));
  }

  @Test
  void aCleanProjectHasNoProblems() {
    final String text =
        new ConsoleReport(FixCommands.GRADLE)
            .format(
                judge(new VerifyResult(List.of(), List.of(), List.of()), VerifyPolicy.defaults()));

    assertThat(text).isEqualTo("Testotter: no problems\n");
  }

  @Test
  void onlyWarningsAreCountedAsWarnings() {
    final VerifyResult result =
        new VerifyResult(
            List.of(ReportFixture.clause("REFUND-004", VerifyState.INPUTS_CHANGED, List.of())),
            List.of(),
            List.of());

    assertThat(new ConsoleReport(FixCommands.GRADLE).format(judge(result, VerifyPolicy.defaults())))
        .startsWith("Testotter: 1 warning\n");
  }

  @Test
  void aReportedPendingClauseNamesItsDate() {
    final VerifyResult result =
        new VerifyResult(List.of(ReportFixture.pending("REFUND-008")), List.of(), List.of());

    assertThat(
            new ConsoleReport(FixCommands.GRADLE)
                .format(
                    judge(result, VerifyPolicy.defaults().with(VerifyState.PENDING, Outcome.WARN))))
        .contains("→ pending until 2027-01-31 (PAY-1); implement the clause, then");
  }

  @Test
  void simpleNamesDropThePackage() {
    assertThat(ConsoleReport.simpleName("com.acme.Outer$Inner#m")).isEqualTo("Outer$Inner#m");
    assertThat(ConsoleReport.simpleName("Root#m")).isEqualTo("Root#m");
  }
}
