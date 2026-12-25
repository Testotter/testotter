package io.github.testotter.spi.lang;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.model.SourceRange;
import java.nio.file.Path;
import java.util.Objects;
import java.util.Optional;

/**
 * A test method found by {@link LanguageAdapter#discoverTests} (LLD §9.1, §9.2).
 *
 * @param id the test ID, such as {@code com.acme.FooSpecTest#bar}
 * @param file the source file
 * @param range the source lines of the method
 * @param managed whether the test is in managed sources
 * @param clause the clause from {@code @TestotterClause}
 * @param specPath the spec path from {@code @TestotterSpec} on the class
 * @param exemptReason the reason from {@code @TestotterExempt}
 * @param pending the marker from {@code @TestotterPending}
 */
public record DiscoveredTest(
    String id,
    Path file,
    SourceRange range,
    boolean managed,
    Optional<ClauseId> clause,
    Optional<String> specPath,
    Optional<String> exemptReason,
    Optional<Pending> pending) {

  /** Rejects missing components. */
  public DiscoveredTest {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(range, "range");
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(specPath, "specPath");
    Objects.requireNonNull(exemptReason, "exemptReason");
    Objects.requireNonNull(pending, "pending");
  }
}
