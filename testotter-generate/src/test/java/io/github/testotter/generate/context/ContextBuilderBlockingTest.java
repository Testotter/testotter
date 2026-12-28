package io.github.testotter.generate.context;

import static io.github.testotter.generate.Fixtures.MANAGED_CLASS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.generate.Fixtures;
import io.github.testotter.generate.plan.GenerationUnit;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Denials, blocks and unreadable files stop the unit. */
class ContextBuilderBlockingTest extends ContextBuilderFixture {

  @Test
  void aFileOutsideTheAllowlistBlocksTheUnit() {
    final GenerationUnit unit = unit();

    final ContextResult support = build(unit, List.of("src/main/java/**"), List.of());
    final ContextResult subject = build(unit, List.of("src/testotterSupport/java/**"), List.of());

    assertThat(support)
        .isEqualTo(
            new ContextResult.Blocked(
                "context policy default: "
                    + SUPPORT.toString().replace('\\', '/')
                    + " is not in generate.contextAllowlist"));
    assertThat(subject).isInstanceOf(ContextResult.Blocked.class);
    assertThat(((ContextResult.Blocked) subject).reason()).contains("RefundService.java");
  }

  @Test
  void aBlockFromAPolicyStopsTheUnitWithBlockedByPolicy() {
    final GenerationUnit unit = unit();

    final ContextResult blocked =
        build(
            unit,
            DefaultContextPolicy.DEFAULT_ALLOWLIST,
            List.of(new TestPolicy("org-policy", Optional.empty(), "", Optional.of("restricted"))));
    final ContextResult denied =
        build(
            unit,
            DefaultContextPolicy.DEFAULT_ALLOWLIST,
            List.of(
                new TestPolicy("org-policy", Optional.of(MANAGED_CLASS), "", Optional.empty())));

    assertThat(blocked)
        .isEqualTo(new ContextResult.Blocked("context policy org-policy: restricted"));
    assertThat(((ContextResult.Blocked) blocked).results(unit))
        .containsExactly(
            new ClauseResult(
                "specs/refund.md",
                unit.targets().get(0).clause().id(),
                ClauseStatus.BLOCKED_BY_POLICY,
                Optional.of("context policy org-policy: restricted")),
            new ClauseResult(
                "specs/refund.md",
                unit.targets().get(1).clause().id(),
                ClauseStatus.BLOCKED_BY_POLICY,
                Optional.of("context policy org-policy: restricted")));
    assertThat(denied)
        .isEqualTo(new ContextResult.Blocked("context policy org-policy: classified"));
  }

  @Test
  void anUnreadableManagedClassIsToe902() {
    final GenerationUnit unit =
        Fixtures.refundUnit(dir, Optional.of(dir.resolve("src/testotterTest/java/Gone.java")));

    final TestotterException e = catchThrowableOfType(TestotterException.class, () -> build(unit));

    assertThat(e.code()).isEqualTo("TOE-902");
    assertThat(e)
        .hasMessageStartingWith(
            "cannot read src/testotterTest/java/Gone.java for the generation context: ");
  }
}
