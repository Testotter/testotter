package io.github.testotter.core.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.groups.Tuple.tuple;

import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The integration level in the deterministic pipeline on the {@code shipments} fixture project
 * (plan T10.1, T10.2, LLD §6, §8, §9.4): lint resolves drivers, probes and fixtures with the real
 * Java adapter, and {@code subjectHash} is the driver and probe signatures and the full source of
 * the spec's fixtures, not the main sources.
 */
class IntegrationLevelPipelineTest {

  private static final String SPEC = "specs/shipment.md";
  private static final String CLAUSE = "clause " + SPEC + " SHIP-001";
  private static final String DRIVER =
      "src/testotterSupport/java/com/acme/support/ShipmentsApiDriver.java";
  private static final String PROBE =
      "src/testotterSupport/java/com/acme/support/ShipmentEventsProbe.java";

  @TempDir private Path dir;

  private Pipeline.Run run() throws IOException {
    return new Pipeline(dir).run();
  }

  private VerifyState state() throws IOException {
    return ResultText.states(run().result()).get(CLAUSE);
  }

  @Test
  void unchangedProjectIsInSyncWithoutFindings() throws IOException {
    FixtureProject.copy("shipments", dir);

    final Pipeline.Run run = run();

    assertThat(run.findings()).isEmpty();
    assertThat(run.discovery().problems()).isEmpty();
    assertThat(ResultText.states(run.result())).isEqualTo(Map.of(CLAUSE, VerifyState.IN_SYNC));
  }

  @Test
  void theFixtureLockMatchesTheCurrentHashes() throws IOException {
    FixtureProject.copy("shipments", dir);

    final LockFile locked = new LockStore(dir).read(SPEC).orElseThrow();

    assertThat(run().currentLocks().get(SPEC))
        .as("regenerate the fixture lock if this fails after an intended fixture change")
        .isEqualTo(locked);
  }

  @Test
  void aProbeSignatureChangeChangesTheInputs() throws IOException {
    FixtureProject.copy("shipments", dir);

    FixtureProject.replace(dir, PROBE, "List<String> received()", "List<String> received(int max)");

    assertThat(state()).isEqualTo(VerifyState.INPUTS_CHANGED);
  }

  @Test
  void aDriverJavadocChangeChangesTheInputs() throws IOException {
    FixtureProject.copy("shipments", dir);

    FixtureProject.replace(dir, DRIVER, "Returns the HTTP status.", "Returns the status code.");

    assertThat(state()).isEqualTo(VerifyState.INPUTS_CHANGED);
  }

  @Test
  void bodiesOfTheDriverAndProbeAndTheMainSourcesDoNotChangeTheInputs() throws IOException {
    FixtureProject.copy("shipments", dir);

    FixtureProject.replace(dir, DRIVER, "return 202;", "return 200 + 2;");
    FixtureProject.replace(dir, PROBE, "return List.of();", "return List.of(\"none\");");
    FixtureProject.replace(
        dir,
        "src/main/java/com/acme/ShipmentService.java",
        "public String ship(String orderId)",
        "public String ship(String orderId, int priority)");

    assertThat(state()).isEqualTo(VerifyState.IN_SYNC);
  }

  @Test
  void anUnknownDriverOrProbeIsTol006AndStopsVerify() throws IOException {
    FixtureProject.copy("shipments", dir);
    FixtureProject.replace(dir, SPEC, "driver: shipments-api", "driver: orders-api");
    FixtureProject.replace(dir, SPEC, "[shipment-events]", "[shipment-events, ledger]");

    assertThat(new Pipeline(dir).lint())
        .extracting(LintFinding::ruleId, LintFinding::line, LintFinding::message)
        .containsExactly(
            tuple("TOL006", 4, "unknown driver: orders-api"),
            tuple("TOL006", 5, "unknown probe: ledger"));
    assertThatExceptionOfType(TestotterException.class)
        .isThrownBy(this::run)
        .satisfies(e -> assertThat(e.code()).isEqualTo("TOE-301"));
  }

  @Test
  void unitKeysOnTheIntegrationSpecAreTol014() throws IOException {
    FixtureProject.copy("shipments", dir);
    FixtureProject.replace(
        dir,
        SPEC,
        "testClass:",
        "subject: com.acme.ShipmentService\ncontextBodies: true\ntestClass:");

    assertThat(new Pipeline(dir).lint())
        .extracting(LintFinding::ruleId, LintFinding::line)
        .containsExactly(tuple("TOL014", 6), tuple("TOL014", 7));
    assertThat(state()).isEqualTo(VerifyState.IN_SYNC);
  }
}
