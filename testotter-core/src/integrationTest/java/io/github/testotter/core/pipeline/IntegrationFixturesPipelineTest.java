package io.github.testotter.core.pipeline;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.groups.Tuple.tuple;

import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.verify.VerifyState;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Fixtures and default class names of integration specs in the deterministic pipeline on the {@code
 * shipments} fixture project (plan T10.2, LLD §6, §8, §9.1, §9.4): the full source of the spec's
 * fixtures is part of {@code subjectHash}, and lint checks fixtures names and class names with the
 * real Java adapter.
 */
class IntegrationFixturesPipelineTest {

  private static final String SPEC = "specs/shipment.md";
  private static final String CLAUSE = "clause " + SPEC + " SHIP-001";
  private static final String SHIPPING_DATA =
      "src/testotterSupport/java/com/acme/support/ShippingData.java";
  private static final String BILLING_DATA =
      "src/testotterSupport/java/com/acme/support/BillingData.java";

  @TempDir private Path dir;

  private VerifyState state() throws IOException {
    return ResultText.states(new Pipeline(dir).run().result()).get(CLAUSE);
  }

  @Test
  void aFixtureValueChangesTheInputsOfTheSpecThatNamesIt() throws IOException {
    FixtureProject.copy("shipments", dir);

    FixtureProject.replace(dir, SHIPPING_DATA, "\"order-1\"", "\"order-2\"");

    assertThat(state()).isEqualTo(VerifyState.INPUTS_CHANGED);
  }

  @Test
  void aFixturesClassThatNoSpecNamesChangesNothing() throws IOException {
    FixtureProject.copy("shipments", dir);

    FixtureProject.replace(dir, BILLING_DATA, "\"invoice-1\"", "\"invoice-2\"");

    assertThat(state()).isEqualTo(VerifyState.IN_SYNC);
  }

  @Test
  void unknownOrRepeatedFixturesAreTol006() throws IOException {
    FixtureProject.copy("shipments", dir);
    FixtureProject.replace(dir, SPEC, "[shipping-data]", "[shipping-data, cards, shipping-data]");

    assertThat(new Pipeline(dir).lint())
        .extracting(LintFinding::ruleId, LintFinding::line, LintFinding::message)
        .containsExactly(
            tuple("TOL006", 7, "fixtures shipping-data is listed more than once"),
            tuple("TOL006", 7, "unknown fixtures: cards"));
  }

  @Test
  void anIntegrationSpecWithoutTestClassNeedsTheIntegrationPackage() throws IOException {
    FixtureProject.copy("shipments", dir);
    FixtureProject.replace(dir, SPEC, "testClass: com.acme.ShipmentSpecTest\n", "");

    assertThat(new Pipeline(dir).lint())
        .extracting(LintFinding::ruleId, LintFinding::line, LintFinding::message)
        .containsExactly(
            tuple(
                "TOL015",
                3,
                "integration spec specs/shipment.md has no 'testClass' and"
                    + " generate.integrationPackage is not set"));
    assertThat(new Pipeline(dir, Optional.of("com.acme.integ")).lint()).isEmpty();
  }
}
