package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.coverage.ClauseCoverage;
import io.github.testotter.core.coverage.CoverageLevel;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link TestotterEngine#coverage} on the {@code refunds} fixture project. */
class CoverageOperationTest {

  @TempDir Path tempDir;

  private static CoverageOptions results() {
    return new CoverageOptions(List.of(TestResources.resourceDir("results/refunds")));
  }

  @Test
  void writesCoverageJsonCoberturaAndHtml() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    final CoverageResult result = fixture.engine().coverage(results());

    assertThat(result.report().clauses())
        .extracting(ClauseCoverage::level)
        .containsExactly(CoverageLevel.L2, CoverageLevel.L1);
    assertThat(result.json())
        .isEqualTo(TestResources.resource("golden/engine/refunds-coverage.json"));
    assertThat(fixture.read("build/testotter/coverage/coverage.json")).isEqualTo(result.json());
    assertThat(fixture.exists("build/testotter/coverage/cobertura.xml")).isTrue();
    assertThat(fixture.exists("build/testotter/coverage/html/index.html")).isTrue();
    assertThat(fixture.exists("build/testotter/verify/verify.json")).isFalse();
    assertThat(result.failed()).isFalse();
  }

  @Test
  void disabledFormatsAreNotWritten() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    fixture
        .engine("testotter: 1\ncoverage: { cobertura: false, html: false }\n")
        .coverage(results());

    assertThat(fixture.exists("build/testotter/coverage/coverage.json")).isTrue();
    assertThat(fixture.exists("build/testotter/coverage/cobertura.xml")).isFalse();
    assertThat(fixture.exists("build/testotter/coverage/html")).isFalse();
  }

  @Test
  void aBreachedThresholdFails() {
    final CoverageResult result =
        new EngineFixture(tempDir)
            .engine("testotter: 1\ncoverage: { minPassing: 0.75 }\n")
            .coverage(results());

    assertThat(result.failed()).isTrue();
    assertThat(result.breaches())
        .singleElement()
        .satisfies(breach -> {
          assertThat(breach.threshold()).isEqualTo("coverage.minPassing");
          assertThat(breach.ratio()).isEqualTo(0.5);
        });
  }

  @Test
  void aMissingReportDirectoryIsAWarning() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    final CoverageResult result =
        fixture.engine().coverage(new CoverageOptions(List.of(Path.of("build/no-reports"))));

    assertThat(fixture.warnings)
        .containsExactly(
            "no test reports in "
                + fixture.dir.resolve("build/no-reports").toString().replace('\\', '/'));
    assertThat(result.report().clauses())
        .extracting(ClauseCoverage::level)
        .containsOnly(CoverageLevel.L1);
  }
}
