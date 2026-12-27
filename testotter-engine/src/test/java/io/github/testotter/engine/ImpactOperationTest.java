package io.github.testotter.engine;

import static io.github.testotter.engine.LockOperationTest.LOCK;
import static io.github.testotter.engine.LockOperationTest.SPEC;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link TestotterEngine#impact}: the {@code INPUTS_CHANGED} clauses by cause. */
class ImpactOperationTest {

  private static final Pattern INPUTS_HASH =
      Pattern.compile("\"inputsHash\": \"sha256:[0-9a-f]+\"");

  @TempDir Path tempDir;

  private EngineFixture lockedFixture() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    assertThat(fixture.engine().lock(new LockOptions(SPEC, Optional.empty())).failed()).isFalse();
    return fixture;
  }

  @Test
  void aProjectInSyncHasNoImpact() {
    final ImpactResult result = lockedFixture().engine().impact(new ImpactOptions());

    assertThat(result.clauses()).isEmpty();
    assertThat(result.failed()).isFalse();
  }

  @Test
  void changedSteeringIsTheCause() {
    final EngineFixture fixture = lockedFixture();
    fixture.replace("testotter/steering/assertj.md", "for all assertions", "for every assertion");

    assertThat(fixture.engine().impact(new ImpactOptions()).clauses())
        .containsExactly(
            new ImpactEntry(SPEC, new ClauseId("REFUND-001"), List.of(ImpactCause.STEERING)),
            new ImpactEntry(SPEC, new ClauseId("REFUND-002"), List.of(ImpactCause.STEERING)));
  }

  @Test
  void changedSubjectAndSupportAreTheCauses() {
    final EngineFixture fixture = lockedFixture();
    fixture.replace(
        "src/main/java/com/acme/RefundService.java",
        "public BigDecimal refund(",
        "public BigDecimal refundAmount(");
    fixture.replace(
        "src/testotterSupport/java/com/acme/support/Orders.java",
        "static BigDecimal amount(",
        "static BigDecimal value(");

    assertThat(fixture.engine().impact(new ImpactOptions()).clauses())
        .extracting(ImpactEntry::causes)
        .containsOnly(List.of(ImpactCause.SUBJECT, ImpactCause.SUPPORT));
  }

  @Test
  void theCurrentTemplateOfAGeneratedEntryIsNoCause() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(LOCK, stale(fixture.read(LOCK)));

    assertThat(fixture.engine().impact(new ImpactOptions()).clauses())
        .extracting(ImpactEntry::causes)
        .containsOnly(List.of(ImpactCause.STEERING, ImpactCause.SUBJECT, ImpactCause.SUPPORT));
  }

  @Test
  void anOlderTemplateOfAGeneratedEntryIsTheCause() {
    final EngineFixture fixture = new EngineFixture(tempDir);
    fixture.write(LOCK, stale(fixture.read(LOCK)).replace("\"junit-unit@1\"", "\"junit-unit@0\""));

    assertThat(fixture.engine().impact(new ImpactOptions()).clauses())
        .extracting(ImpactEntry::causes)
        .containsOnly(
            List.of(
                ImpactCause.STEERING,
                ImpactCause.SUBJECT,
                ImpactCause.SUPPORT,
                ImpactCause.TEMPLATE));
  }

  @Test
  void withoutAChangedStoredComponentThePendingFlagIsTheCause() {
    final EngineFixture fixture = lockedFixture();
    fixture.write(LOCK, stale(fixture.read(LOCK)));

    assertThat(fixture.engine().impact(new ImpactOptions()).clauses())
        .extracting(ImpactEntry::causes)
        .containsOnly(List.of(ImpactCause.PENDING));
  }

  /** The lock with every {@code inputsHash} replaced, so verify reports INPUTS_CHANGED. */
  private static String stale(final String lock) {
    final Matcher matcher = INPUTS_HASH.matcher(lock);
    return matcher.replaceAll("\"inputsHash\": \"sha256:" + "0".repeat(64) + "\"");
  }
}
