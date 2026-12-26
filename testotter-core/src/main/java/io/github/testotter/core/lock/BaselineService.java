package io.github.testotter.core.lock;

import io.github.testotter.spi.lang.DiscoveredTest;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Objects;

/**
 * Creates the baseline of accepted hand-written tests (LLD §11.2, {@code testotterBaseline}): every
 * hand-written test that is not {@code @TestotterExempt}, so that verifying the same project right
 * after reports no {@code ORPHAN_NEW}. Entries whose test is gone later are reported by the
 * verifier as "baseline can shrink".
 */
public final class BaselineService {

  private final Clock clock;

  /**
   * Creates the service.
   *
   * @param clock the clock for {@code createdAt}
   */
  public BaselineService(final Clock clock) {
    this.clock = Objects.requireNonNull(clock, "clock");
  }

  /**
   * Creates a baseline from discovered tests.
   *
   * @param tests the discovered managed and hand-written tests
   * @return the baseline; {@code createdAt} is the clock's instant, truncated to seconds
   */
  public Baseline create(final List<DiscoveredTest> tests) {
    return Baseline.of(
        clock.instant().truncatedTo(ChronoUnit.SECONDS),
        tests.stream()
            .filter(test -> !test.managed() && test.exemptReason().isEmpty())
            .map(DiscoveredTest::id)
            .toList());
  }
}
