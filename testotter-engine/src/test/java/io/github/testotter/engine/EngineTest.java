package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.engine.config.ConfigLoader;
import io.github.testotter.engine.config.ConfigOverrides;
import io.github.testotter.engine.extension.ExtensionSource;
import io.github.testotter.engine.fixtures.BrokenReportSink;
import io.github.testotter.engine.fixtures.DenyVerifyPolicy;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.policy.PolicyEnforcer;
import io.github.testotter.spi.report.ReportSink;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

/** Engine creation, policy checks, report sinks and the effective configuration. */
class EngineTest {

  private static final String DENY = "testotter: 1\nextensions: { enabled: [deny-java] }\n";

  @TempDir Path tempDir;

  static Stream<Consumer<TestotterEngine>> operations() {
    return Stream.of(
        engine -> engine.lint(new LintOptions(false)),
        engine -> engine.verify(new VerifyOptions()),
        engine -> engine.coverage(new CoverageOptions(List.of())),
        engine -> engine.baseline(new BaselineOptions()),
        engine -> engine.lock(new LockOptions(LockOperationTest.SPEC, Optional.empty())),
        engine -> engine.impact(new ImpactOptions()),
        TestotterEngine::effectiveConfig);
  }

  @ParameterizedTest
  @MethodSource("operations")
  void aDeniedConfigurationStopsEveryOperation(final Consumer<TestotterEngine> operation) {
    final EngineFixture fixture = new EngineFixture(tempDir);
    try (TestotterEngine engine =
        fixture.engine(DENY, Map.of(PolicyEnforcer.class, List.of(DenyVerifyPolicy.class)))) {
      assertThatThrownBy(() -> operation.accept(engine))
          .isInstanceOfSatisfying(
              TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-401"))
          .hasMessageContaining("policy deny-java denied the configuration for ");
      assertThat(fixture.read("build/testotter/audit/audit.jsonl"))
          .contains("\"outcome\":\"denied\"")
          .contains("\"projectId\":\"refunds\"");
      assertThat(fixture.exists("build/testotter/verify/verify.json")).isFalse();
    }
  }

  @Test
  void anUnknownLanguageIsAnError() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    assertThatThrownBy(() -> fixture.engine("testotter: 1\nlanguage: cobol\n"))
        .isInstanceOfSatisfying(
            TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-701"))
        .hasMessageContaining("no language adapter cobol");
  }

  @Test
  void aFailingReportSinkIsAWarning() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    try (TestotterEngine engine =
        fixture.engine(
            "testotter: 1\nextensions: { enabled: [broken-sink] }\n",
            Map.of(ReportSink.class, List.of(BrokenReportSink.class)))) {
      assertThat(engine.verify(new VerifyOptions()).failed()).isFalse();
      assertThat(fixture.warnings)
          .containsExactly("report sink broken-sink failed for VERIFY: dashboard unavailable");
    }
  }

  @Test
  void aFailingRequiredReportSinkStopsTheOperation() {
    try (TestotterEngine engine =
        new EngineFixture(tempDir)
            .engine(
                """
                testotter: 1
                extensions:
                  enabled: [broken-sink]
                  broken-sink: { settings: { required: true } }
                """,
                Map.of(ReportSink.class, List.of(BrokenReportSink.class)))) {
      assertThatThrownBy(() -> engine.verify(new VerifyOptions()))
          .isInstanceOfSatisfying(
              TestotterException.class, e -> assertThat(e.code()).isEqualTo("TOE-504"));
    }
  }

  @Test
  void theEffectiveConfigurationHasItsSources() {
    try (TestotterEngine engine =
        new EngineFixture(tempDir).engine("testotter: 1\nspecs: [specs]\n")) {
      assertThat(engine.effectiveConfig().render())
          .contains("specs = [specs]  # testotter.yaml:2")
          .contains("language = java  # default");
    }
  }

  @Test
  void anExplicitLayoutIsUsed() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    final EngineEnvironment env =
        EngineEnvironment.of(
                fixture.dir,
                List.of(ExtensionSource.builtIn(Thread.currentThread().getContextClassLoader())))
            .withLayout(
                new ProjectLayout(
                    fixture.dir,
                    List.of(fixture.dir.resolve("src/main/java")),
                    List.of(fixture.dir.resolve("src/testotterSupport/java")),
                    List.of(fixture.dir.resolve("src/testotterTest/java")),
                    List.of(),
                    List.of(),
                    List.of()));
    try (TestotterEngine engine =
        TestotterEngine.create(
            ConfigLoader.parse("testotter: 1\n", "testotter.yaml", ConfigOverrides.none("test")),
            env)) {
      // Without hand-written test sources, the baseline entry has no test any more.
      assertThat(engine.verify(new VerifyOptions()).report().baselineCanShrink())
          .containsExactly("com.acme.LegacyRefundTest#zeroAmountRefundsNothing");
    }
  }

  @Test
  void theVersionIsTheProjectVersion() {
    assertThat(TestotterVersion.current()).isNotBlank().doesNotContain("${");
    assertThat(TestotterVersion.spi("0.1.0-SNAPSHOT")).isEqualTo("0.1");
    assertThat(TestotterVersion.spi("1.2.3")).isEqualTo("1.2");
    assertThat(TestotterVersion.spi("2")).isEqualTo("2");
  }
}
