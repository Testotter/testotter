package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.generate.ClauseStatus;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * {@code generate} names the class of an integration spec without {@code testClass} after {@code
 * generate.integrationPackage} before the service runs (plan T10.2, LLD §9.1, §25.2).
 */
class IntegrationClassNameTest {

  private static final String CONFIG = "testotter: 1\n";

  @TempDir Path tempDir;

  private final RecordingGeneration service = new RecordingGeneration();

  private TestotterEngine engine(final EngineFixture fixture) {
    return fixture.engine(CONFIG, Map.of(), env -> env.withGenerationService(service));
  }

  private static GenerateOptions options() {
    return new GenerateOptions(
        List.of("specs/refund.md"),
        List.of(new ClauseId("REFUND-001")),
        false,
        false,
        false,
        true,
        false);
  }

  /** An integration spec without {@code testClass} and the driver it names. */
  private static void shipments(final EngineFixture fixture) {
    fixture.write(
        "specs/shipments/shipment-api.md",
        "---\ntestotter: 1\nlevel: integration\ndriver: shipments\n---\n# Shipments\n");
    fixture.write(
        "src/testotterSupport/java/com/acme/support/ShipmentsDriver.java",
        """
        package com.acme.support;

        import io.github.testotter.junit.TestotterDriver;

        /** Calls the shipments API. */
        @TestotterDriver("shipments")
        public class ShipmentsDriver {}
        """);
  }

  @Test
  void anIntegrationSpecWithoutAClassNameFailsBeforeTheService() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    shipments(fixture);

    try (TestotterEngine engine = engine(fixture)) {
      assertThatThrownBy(() -> engine.generate(options()))
          .isInstanceOfSatisfying(
              TestotterException.class,
              e -> {
                assertThat(e.code()).isEqualTo("TOE-303");
                assertThat(e.getMessage())
                    .isEqualTo(
                        "integration spec specs/shipments/shipment-api.md has no 'testClass' and"
                            + " generate.integrationPackage is not set");
              });
    }
    assertThat(service.requests).isEmpty();
  }

  @Test
  void theIntegrationPackageNamesTheClassOfAnIntegrationSpec() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    shipments(fixture);
    fixture.write(
        "specs/shipment-api.md",
        """
        ---
        testotter: 1
        level: integration
        driver: shipments
        testClass: org.myservice.integ.shipments.ShipmentApiSpecTest
        ---
        # Copy
        """);
    service.answer(ClauseStatus.ACCEPTED, null);

    try (TestotterEngine engine =
        fixture.engine(
            CONFIG + "generate:\n  integrationPackage: org.myservice.integ\n",
            Map.of(),
            env -> env.withGenerationService(service))) {
      assertThatThrownBy(() -> engine.generate(options()))
          .isInstanceOfSatisfying(
              TestotterException.class,
              e ->
                  assertThat(e.getMessage())
                      .isEqualTo(
                          "specs specs/shipment-api.md and specs/shipments/shipment-api.md both"
                              + " generate the test class"
                              + " org.myservice.integ.shipments.ShipmentApiSpecTest"));
    }
    assertThat(service.requests).isEmpty();
  }
}
