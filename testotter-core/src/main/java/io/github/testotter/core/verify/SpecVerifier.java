package io.github.testotter.core.verify;

import io.github.testotter.core.hash.InputsHash;
import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** The clause states of one spec and the states of its managed class's other tests (LLD §12.2). */
final class SpecVerifier {

  private final VerifyInput input;
  private final CurrentSpec current;
  private final Optional<LockFile> lock;
  private final List<DiscoveredTest> managed;
  private final boolean fixtureEdited;
  private final Set<ClauseId> renamedFrom = new HashSet<>();

  /**
   * Creates the verifier of one spec.
   *
   * @param input the verifier input
   * @param current the spec
   * @param lock its lock file
   * @param managed the tests of its managed class, empty if it has none
   */
  SpecVerifier(
      final VerifyInput input,
      final CurrentSpec current,
      final Optional<LockFile> lock,
      final List<DiscoveredTest> managed) {
    this.input = input;
    this.current = current;
    this.lock = lock;
    this.managed = managed;
    this.fixtureEdited =
        !managed.isEmpty()
            && lock.isPresent()
            && !lock.get().fixtureHash().equals(input.fixtureHashes().get(managed.get(0).file()));
  }

  /** One verdict per clause, in spec order. */
  List<ClauseVerdict> clauses() {
    return current.spec().clauses().stream().map(this::verdict).toList();
  }

  /**
   * States of the managed tests that no clause reports: without {@code @TestotterClause}, or of a
   * clause that is not in the spec (and not the old ID of a pending rename). Call after {@link
   * #clauses()}.
   */
  Map<DiscoveredTest, VerifyState> testStates() {
    final Set<ClauseId> clauseIds = new HashSet<>();
    current.spec().clauses().forEach(clause -> clauseIds.add(clause.id()));
    final Map<DiscoveredTest, VerifyState> states = new LinkedHashMap<>();
    for (final DiscoveredTest test : managed) {
      final Optional<ClauseId> clause = test.clause();
      if (clause.isEmpty()) {
        states.put(test, VerifyState.TEST_EDITED);
      } else if (!clauseIds.contains(clause.get()) && !renamedFrom.contains(clause.get())) {
        states.put(test, VerifyState.CLAUSE_REMOVED);
      }
    }
    return states;
  }

  private ClauseVerdict verdict(final Clause clause) {
    final Optional<LockEntry> entry = lock.map(file -> file.clauses().get(clause.id()));
    final List<DiscoveredTest> claiming =
        managed.stream().filter(test -> test.clause().equals(Optional.of(clause.id()))).toList();
    final Optional<Pending> pending =
        input.pendingEnabled()
            ? InputsHash.effectivePending(current.spec(), clause)
            : Optional.empty();
    return new ClauseVerdict(
        current.path(),
        clause.id(),
        state(clause, entry, claiming, pending),
        claiming.stream().map(DiscoveredTest::id).toList(),
        pending);
  }

  private VerifyState state(
      final Clause clause,
      final Optional<LockEntry> entry,
      final List<DiscoveredTest> claiming,
      final Optional<Pending> pending) {
    final Optional<ClauseId> renamed =
        clause
            .renamedFrom()
            .filter(old ->
                entry.isEmpty() && lock.filter(f -> f.clauses().containsKey(old)).isPresent());
    if (renamed.isPresent()) {
      renamedFrom.add(renamed.get());
      return VerifyState.RENAME_PENDING;
    }
    if (claiming.size() > 1) {
      return VerifyState.DUPLICATE_TEST;
    }
    if (claiming.isEmpty()) {
      return pending.isPresent() ? VerifyState.PENDING : VerifyState.MISSING_TEST;
    }
    return entry
        .map(e -> tested(clause, claiming.get(0), e, pending))
        .orElse(VerifyState.TEST_EDITED);
  }

  /** The state of a locked clause with exactly one test, in the precedence order of LLD §12.2. */
  private VerifyState tested(
      final Clause clause,
      final DiscoveredTest test,
      final LockEntry entry,
      final Optional<Pending> pending) {
    if (!entry.test().equals(test.id())
        || !entry.testHash().equals(input.testHashes().get(test.id()))
        || fixtureEdited) {
      return VerifyState.TEST_EDITED;
    }
    if (!entry.clauseHash().equals(current.clauseHashes().get(clause.id()))) {
      return VerifyState.SPEC_CHANGED;
    }
    if (!entry.inputsHash().equals(current.inputsHashes().get(clause.id()))) {
      return VerifyState.INPUTS_CHANGED;
    }
    return pending.isPresent() && test.pending().isPresent()
        ? VerifyState.PENDING
        : VerifyState.IN_SYNC;
  }
}
