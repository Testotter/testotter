package io.github.testotter.generate.context;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.spec.SpecDiscovery;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.generate.Budget;
import io.github.testotter.generate.Fixtures;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.generate.plan.PlannedClause;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.model.Spec;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * The context of an integration spec with the real Java adapter (plan T10.1, LLD §10.2): the driver
 * and probe API is the subject, signatures only, and every file passes the policies.
 */
class IntegrationContextTest {

  private static final Path DRIVER =
      Path.of("src/testotterSupport/java/com/acme/support/ApiDriver.java");
  private static final Path PROBE =
      Path.of("src/testotterSupport/java/com/acme/support/EventsProbe.java");
  private static final Path ORDERS =
      Path.of("src/testotterSupport/java/com/acme/support/Orders.java");
  private static final String SPEC =
      """
      ---
      testotter: 1
      level: integration
      driver: shipments-api
      probes: [shipment-events]
      testClass: com.acme.ShipmentSpecTest
      ---
      ## SHIP-001 A requested shipment publishes an event
      - When a shipment is requested
      - Then a ShipmentRequested event appears within 10 seconds
      """;

  @TempDir Path dir;

  private void write(final Path file, final String text) throws IOException {
    Files.createDirectories(dir.resolve(file).getParent());
    Files.writeString(dir.resolve(file), text, StandardCharsets.UTF_8);
  }

  private void project(final String spec) throws IOException {
    write(Path.of("specs/shipment.md"), spec);
    write(
        DRIVER,
        """
        package com.acme.support;

        /** Calls the shipments API. */
        @TestotterDriver("shipments-api")
        public class ApiDriver {
            /** POST /shipments. Returns the HTTP status. */
            public int requestShipment(String orderId) {
                return 202;
            }
        }
        """);
    write(
        PROBE,
        """
        package com.acme.support;

        import java.util.List;

        /** Reads the shipment-events queue. */
        @TestotterProbe("shipment-events")
        public class EventsProbe {
            /** The order IDs received since the test started. */
            public List<String> received() {
                return List.of("from-the-queue");
            }
        }
        """);
    write(
        ORDERS,
        """
        package com.acme.support;

        public final class Orders {
            public static String paid() {
                return "order-1";
            }
        }
        """);
  }

  private ContextResult build(final List<String> allowlist) throws IOException {
    final Spec spec =
        SpecParser.parse(SpecDiscovery.find(dir, SpecDiscovery.DEFAULT_GLOBS).get(0))
            .spec()
            .orElseThrow();
    final GenerationUnit unit =
        new GenerationUnit(
            "specs/shipment.md",
            spec,
            List.of(
                new PlannedClause(
                    spec.clauses().get(0),
                    VerifyState.MISSING_TEST,
                    Optional.empty(),
                    Optional.empty())),
            List.of(),
            List.of(),
            Optional.empty());
    final ContextPolicyChain chain =
        new ContextPolicyChain(new DefaultContextPolicy(List.of(), allowlist), List.of());
    return new ContextBuilder(new JavaLanguageAdapter(), Fixtures.layout(dir), chain)
        .build(
            unit,
            new EffectiveSteering(List.of(), "", "sha256:steering"),
            new Budget(BigDecimal.ONE, 1000, 10));
  }

  @Test
  void theDriverAndProbeApiIsTheSubject() throws IOException {
    project(SPEC);

    final GenerationContext context =
        ContextBuilderFixture.built(build(DefaultContextPolicy.DEFAULT_ALLOWLIST));

    assertThat(context.subject().canonicalText())
        .contains(
            "@TestotterDriver(\"shipments-api\")",
            "POST /shipments. Returns the HTTP status.",
            "public int requestShipment(String orderId);",
            "@TestotterProbe(\"shipment-events\")",
            "public List<String> received();")
        .doesNotContain("return 202", "from-the-queue", "Orders");
    assertThat(context.subject().canonicalText().indexOf("ApiDriver"))
        .isLessThan(context.subject().canonicalText().indexOf("EventsProbe"));
    assertThat(context.support().canonicalText()).contains("public static String paid();");
    assertThat(context.files()).containsExactly(DRIVER, PROBE, ORDERS);
  }

  @Test
  void contextBodiesHasNoEffectOnAnIntegrationSpec() throws IOException {
    project(SPEC.replace("testClass:", "contextBodies: true\ntestClass:"));

    final GenerationContext context =
        ContextBuilderFixture.built(build(DefaultContextPolicy.DEFAULT_ALLOWLIST));

    assertThat(context.subject().canonicalText()).doesNotContain("return 202", "from-the-queue");
  }

  @Test
  void aDriverOutsideTheAllowlistBlocksTheUnit() throws IOException {
    project(SPEC);

    final ContextResult result = build(List.of("src/main/java/**"));

    assertThat(result)
        .isEqualTo(
            new ContextResult.Blocked(
                "context policy default: "
                    + DRIVER.toString().replace('\\', '/')
                    + " is not in generate.contextAllowlist"));
  }
}
