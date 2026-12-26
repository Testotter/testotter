package io.github.testotter.core.coverage;

import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.LineRole;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The coverage of one clause (LLD §11.3, §13).
 *
 * @param spec the spec path with {@code /} separators
 * @param clause the clause ID
 * @param state the verifier state
 * @param tests the managed tests of the clause, in discovery order
 * @param result the result of the tests, empty if the clause has none
 * @param level the coverage level
 * @param lines the role of each line of the clause except prose, by 1-based line number
 * @param assertedThenLines the current lines of the {@code Then} steps the test asserts, from the
 *     lock's asserted step indexes (LLD §11.1), sorted
 */
public record ClauseCoverage(
    String spec,
    ClauseId clause,
    VerifyState state,
    List<CoveredTest> tests,
    Optional<RunResult> result,
    CoverageLevel level,
    Map<Integer, LineRole> lines,
    Set<Integer> assertedThenLines) {

  /** Rejects missing components and copies the collections, lines sorted by number. */
  public ClauseCoverage {
    Objects.requireNonNull(spec, "spec");
    Objects.requireNonNull(clause, "clause");
    Objects.requireNonNull(state, "state");
    tests = List.copyOf(tests);
    Objects.requireNonNull(result, "result");
    Objects.requireNonNull(level, "level");
    lines = Collections.unmodifiableSortedMap(new TreeMap<>(lines));
    assertedThenLines = Collections.unmodifiableSortedSet(new TreeSet<>(assertedThenLines));
  }
}
