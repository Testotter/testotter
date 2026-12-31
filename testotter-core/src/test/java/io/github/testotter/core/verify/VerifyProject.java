package io.github.testotter.core.verify;

import io.github.testotter.core.lock.Baseline;
import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.Pending;
import io.github.testotter.model.SourceRange;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A mutable verifier fixture: by default one spec {@code specs/refund.md} with clauses REFUND-001
 * and REFUND-002, the managed class {@code com.acme.RefundSpecTest} with one test per clause, and a
 * lock that matches them, so every clause is {@code IN_SYNC}. Scenarios change one thing.
 */
final class VerifyProject {

  static final String SPEC = "specs/refund.md";
  static final String CLASS = "com.acme.RefundSpecTest";
  static final ClauseId ONE = new ClauseId("REFUND-001");
  static final ClauseId TWO = new ClauseId("REFUND-002");
  static final Path DIR = Path.of("project").toAbsolutePath();
  static final Path MANAGED_FILE =
      DIR.resolve("src/testotterTest/java/com/acme/RefundSpecTest.java");
  static final Pending PENDING = new Pending("PAY-1", LocalDate.of(2027, 1, 31));

  final Map<ClauseId, Clause> clauses = new LinkedHashMap<>();
  final Map<ClauseId, String> clauseHashes = new HashMap<>();
  final Map<ClauseId, String> inputsHashes = new HashMap<>();
  final List<DiscoveredTest> tests = new ArrayList<>();
  final Map<String, String> testHashes = new HashMap<>();
  final Map<ClauseId, LockEntry> lockEntries = new LinkedHashMap<>();
  final List<String> baseline = new ArrayList<>();
  final List<String> excludes = new ArrayList<>();
  Optional<Pending> specPending = Optional.empty();
  String lockedClass = CLASS;
  String lockedFixtureHash = "sha256:fixture";
  String currentFixtureHash = "sha256:fixture";
  boolean hasLock = true;
  boolean hasBaseline = true;
  boolean pendingEnabled;

  VerifyProject() {
    clause(clause(ONE, Optional.empty(), Optional.empty()));
    clause(clause(TWO, Optional.empty(), Optional.empty()));
    managed(CLASS + "#first", Optional.of(ONE));
    managed(CLASS + "#second", Optional.of(TWO));
    lock(ONE, CLASS + "#first");
    lock(TWO, CLASS + "#second");
  }

  static Clause clause(
      final ClauseId id, final Optional<ClauseId> renamedFrom, final Optional<Pending> pending) {
    return new Clause(
        id,
        "title",
        List.of(),
        Optional.empty(),
        List.of(),
        renamedFrom,
        pending,
        new SourceRange(1, 2),
        Map.of());
  }

  VerifyProject clause(final Clause clause) {
    clauses.put(clause.id(), clause);
    clauseHashes.put(clause.id(), "sha256:clause-" + clause.id());
    inputsHashes.put(clause.id(), "sha256:inputs-" + clause.id());
    return this;
  }

  VerifyProject managed(final String id, final Optional<ClauseId> clause) {
    return test(
        new DiscoveredTest(
            id,
            MANAGED_FILE,
            new SourceRange(3, 4),
            true,
            clause,
            Optional.of(SPEC),
            Optional.empty(),
            Optional.empty()));
  }

  VerifyProject handWritten(final String id, final String file, final Optional<String> exempt) {
    return test(
        new DiscoveredTest(
            id,
            DIR.resolve(file),
            new SourceRange(3, 4),
            false,
            Optional.empty(),
            Optional.empty(),
            exempt,
            Optional.empty()));
  }

  VerifyProject test(final DiscoveredTest test) {
    tests.add(test);
    testHashes.put(test.id(), "sha256:test-" + test.id());
    return this;
  }

  VerifyProject lock(final ClauseId clause, final String test) {
    lockEntries.put(
        clause,
        new LockEntry(
            "sha256:clause-" + clause,
            "sha256:inputs-" + clause,
            test,
            "sha256:test-" + test,
            List.of(),
            List.of(),
            new Provenance(
                "scripted", "m", "junit-unit@1", "s", "s", "s", false, Instant.EPOCH, "0.1.0"),
            Optional.empty()));
    return this;
  }

  Spec spec(final Path path) {
    return new Spec(
        path,
        1,
        Level.UNIT,
        Optional.of("com.acme.RefundService"),
        Optional.empty(),
        List.of(),
        List.of(),
        List.of(),
        List.of(),
        Optional.empty(),
        Optional.empty(),
        Optional.empty(),
        false,
        specPending,
        List.copyOf(clauses.values()));
  }

  VerifyInput input() {
    return new VerifyInput(
        Path.of("project"),
        List.of(new CurrentSpec(spec(Path.of(SPEC)), clauseHashes, inputsHashes)),
        hasLock
            ? Map.of(SPEC, LockFile.of(SPEC, lockedClass, lockedFixtureHash, lockEntries))
            : Map.of(),
        hasBaseline ? Optional.of(Baseline.of(Instant.EPOCH, baseline)) : Optional.empty(),
        tests,
        testHashes,
        Map.of(MANAGED_FILE, currentFixtureHash),
        excludes,
        pendingEnabled);
  }

  VerifyResult verify() {
    return Verifier.verify(input());
  }
}
