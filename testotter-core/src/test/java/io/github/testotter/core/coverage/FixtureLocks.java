package io.github.testotter.core.coverage;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.model.ClauseId;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Lock files of the Cobertura fixture, with {@code assertedThenSteps}. */
final class FixtureLocks {

  private static final String REFUND = CoberturaFixture.REFUND;
  private static final String CLASS = CoberturaFixture.CLASS;

  private FixtureLocks() {}

  /** Index 1 is a {@code Given}; 99 and -1 are out of range: all three are ignored. */
  static Map<String, LockFile> locks() {
    return Map.of(
        REFUND,
        LockFile.of(
            REFUND,
            CLASS,
            "sha256:fixture",
            Map.of(
                new ClauseId("REFUND-001"), entry(CLASS + "#full", List.of(4, 1, 99, -1)),
                new ClauseId("REFUND-002"), entry(CLASS + "#late", List.of(2)))));
  }

  static LockEntry entry(final String test, final List<Integer> asserted) {
    return new LockEntry(
        "sha256:clause",
        "sha256:inputs",
        test,
        "sha256:test",
        asserted,
        List.of(),
        new Provenance(
            "scripted", "m", "junit-unit@1", "s", "s", "s", false, Instant.EPOCH, "0.1.0"),
        Optional.empty());
  }
}
