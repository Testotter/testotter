package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.model.TestotterException;
import java.io.File;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link TestotterEngine#lint} on the {@code refunds} fixture project. */
class LintOperationTest {

  private static final String SPEC = "specs/refund.md";
  private static final String HEADING =
      """
      ## Partial refund
      - When a partial refund is requested
      - Then the partial amount is refunded
      """;

  @TempDir Path tempDir;

  @Test
  void aCleanProjectHasNoFindings() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    final LintResult result = fixture.engine().lint(new LintOptions(false));

    assertThat(result.findings()).isEmpty();
    assertThat(result.failed()).isFalse();
    assertThat(fixture.read("build/testotter/lint/lint.json")).isEqualTo(result.json());
  }

  @Test
  void anIntegrationSpecWithoutTestClassIsTol015UntilTheIntegrationPackageIsSet() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(
        "specs/shipments/shipment-api.md",
        "---\ntestotter: 1\nlevel: integration\ndriver: shipments\n---\n# Shipments\n");

    final LintResult unset = fixture.engine().lint(new LintOptions(false));
    final LintResult set =
        fixture
            .engine("testotter: 1\ngenerate:\n  integrationPackage: org.myservice.integ\n")
            .lint(new LintOptions(false));

    assertThat(unset.findings())
        .filteredOn(finding -> "TOL015".equals(finding.ruleId()))
        .extracting(LintFinding::path, LintFinding::line, LintFinding::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(
                "specs/shipments/shipment-api.md",
                3,
                "integration spec specs/shipments/shipment-api.md has no 'testClass' and"
                    + " generate.integrationPackage is not set"));
    assertThat(set.findings()).extracting(LintFinding::ruleId).doesNotContain("TOL015");
  }

  @Test
  void findingsWithErrorsFail() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(SPEC, fixture.read(SPEC) + "\n" + HEADING);

    final LintResult result = fixture.engine().lint(new LintOptions(false));

    assertThat(result.findings()).extracting(LintFinding::ruleId).contains("TOL001");
    assertThat(result.fixedSpecs()).isEmpty();
    assertThat(result.failed()).isTrue();
    assertThat(fixture.read(SPEC)).contains("## Partial refund");
  }

  @Test
  void fixAppliesTheAutoFixesAndLintsAgain() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(SPEC, fixture.read(SPEC) + "\n" + HEADING);

    final LintResult result = fixture.engine().lint(new LintOptions(true));

    assertThat(result.fixedSpecs()).containsExactly(SPEC);
    assertThat(result.findings()).extracting(LintFinding::ruleId).doesNotContain("TOL001");
    assertThat(fixture.read(SPEC)).contains("## REFUND-003 Partial refund");
  }

  @Test
  void aSpecThatCannotBeWrittenIsAnError() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(SPEC, fixture.read(SPEC) + "\n" + HEADING);
    final File file = fixture.dir.resolve(SPEC).toFile();
    assumeTrue(file.setWritable(false) && !file.canWrite());

    assertThatThrownBy(() -> fixture.engine().lint(new LintOptions(true)))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-703"))
        .hasMessageContaining("cannot write the fixed specs");
  }

  @Test
  void fixWithoutFixableFindingsChangesNothing() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    final LintResult result = fixture.engine().lint(new LintOptions(true));

    assertThat(result.fixedSpecs()).isEmpty();
  }
}
