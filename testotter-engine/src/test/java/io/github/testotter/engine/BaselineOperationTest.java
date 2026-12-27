package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link TestotterEngine#baseline} on the {@code refunds} fixture project. */
class BaselineOperationTest {

  private static final String LEGACY = "com.acme.LegacyRefundTest#zeroAmountRefundsNothing";

  @TempDir Path tempDir;

  @Test
  void aNewHandWrittenTestJoinsTheBaselineAndVerifyPasses() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(
        "src/test/java/com/acme/NewRefundTest.java",
        """
        package com.acme;

        import org.junit.jupiter.api.Test;

        class NewRefundTest {
          @Test
          void works() {}
        }
        """);
    assertThat(fixture.engine().verify(new VerifyOptions()).failed()).isTrue();

    final BaselineResult result = fixture.engine().baseline(new BaselineOptions());

    assertThat(result.added()).containsExactly("com.acme.NewRefundTest#works");
    assertThat(result.removed()).isEmpty();
    assertThat(result.file()).isEqualTo("testotter/baseline.json");
    assertThat(result.baseline().tests()).containsExactly(LEGACY, "com.acme.NewRefundTest#works");
    assertThat(result.baseline().createdAt()).isEqualTo(EngineFixture.NOW);
    assertThat(result.failed()).isFalse();
    assertThat(fixture.engine().verify(new VerifyOptions()).failed()).isFalse();
  }

  @Test
  void aRemovedTestLeavesTheBaseline() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.replace(
        "src/test/java/com/acme/LegacyRefundTest.java",
        "zeroAmountRefundsNothing",
        "zeroAmountIsFree");

    final BaselineResult result = fixture.engine().baseline(new BaselineOptions());

    assertThat(result.added()).containsExactly("com.acme.LegacyRefundTest#zeroAmountIsFree");
    assertThat(result.removed()).containsExactly(LEGACY);
  }

  @Test
  void theBaselinePathIsConfigurable() {
    final EngineFixture fixture = new EngineFixture(tempDir);

    final BaselineResult result =
        fixture
            .engine("testotter: 1\nverify: { orphans: { baseline: config/orphans.json } }\n")
            .baseline(new BaselineOptions());

    assertThat(result.file()).isEqualTo("config/orphans.json");
    assertThat(result.added()).containsExactly(LEGACY);
    assertThat(fixture.exists("config/orphans.json")).isTrue();
  }
}
