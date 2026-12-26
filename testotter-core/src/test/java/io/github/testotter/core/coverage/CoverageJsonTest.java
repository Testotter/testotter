package io.github.testotter.core.coverage;

import static io.github.testotter.core.coverage.CoverageFixture.SPEC;
import static io.github.testotter.core.coverage.CoverageFixture.spec;
import static io.github.testotter.core.coverage.CoverageFixture.test;
import static io.github.testotter.core.coverage.CoverageFixture.verdict;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.TestStatus;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The {@code coverage.json} format (LLD §11.3). */
class CoverageJsonTest {

  private static final String OTHER = "specs/payment/chargeback.md";

  @TempDir Path dir;

  private static CoverageReport twoSpecs() {
    final List<ClauseVerdict> verdicts =
        List.of(
            new ClauseVerdict(
                OTHER,
                new ClauseId("CHARGE-001"),
                VerifyState.MISSING_TEST,
                List.of(),
                Optional.empty()),
            verdict("REFUND-001", VerifyState.IN_SYNC, "full"),
            verdict("REFUND-002", VerifyState.IN_SYNC, "late"),
            verdict("REFUND-003", VerifyState.TEST_EDITED, "partial"));
    return CoverageEngine.compute(
        new CoverageInput(
            List.of(
                spec(SPEC, List.of("REFUND-001", "REFUND-002", "REFUND-003")),
                spec(OTHER, List.of("CHARGE-001"))),
            new VerifyResult(verdicts, List.of(), List.of()),
            new TestResults(
                Map.of(
                    test("full"), TestStatus.PASSED,
                    test("late"), TestStatus.PASSED,
                    test("partial"), TestStatus.FAILED),
                List.of()),
            Set.of(test("late")),
            Map.of(
                SPEC,
                LockFile.of(
                    SPEC,
                    CoverageFixture.CLASS,
                    "sha256:fixture",
                    Map.of(
                        new ClauseId("REFUND-001"), FixtureLocks.entry(test("full"), List.of(3))))),
            Map.of(
                test("full"),
                "src/testotterTest/java/com/acme/payment/RefundServiceSpecTest.java")));
  }

  private static String golden(final String name) throws IOException {
    try (InputStream in =
        Objects.requireNonNull(
            CoverageJsonTest.class.getResourceAsStream("/golden/coverage/" + name))) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  @Test
  void theReportMatchesTheGoldenFile() throws IOException {
    assertThat(CoverageJson.toJson(twoSpecs())).isEqualTo(golden("coverage.json"));
  }

  @Test
  void ratiosAreRoundedToTwoDecimals() {
    assertThat(CoverageJson.toJson(CoverageReportTest.lldExample()))
        .contains(
            """
              "summary" : {
                "clauses" : 42,
                "L0" : 2,
                "L1" : 3,
                "L2" : 30,
                "L3" : 7,
                "strongRatio" : 0.17,
                "passingRatio" : 0.88
              },\
            """);
  }

  @Test
  void writeCreatesTheDirectories() throws IOException {
    final Path file = dir.resolve("build/testotter/coverage/coverage.json");

    CoverageJson.write(file, twoSpecs());

    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(golden("coverage.json"));
  }
}
