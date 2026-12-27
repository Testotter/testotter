package io.github.testotter.engine;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The clauses a lock call targets and the managed test of each (LLD §11.1). A clause is refused
 * unless exactly one managed test of the spec's test class claims it and it is not renamed.
 *
 * @param spec the spec path
 * @param testClass the spec's test class, if any clause could be locked
 * @param tests the test of every lockable clause, in spec order
 * @param refused the refused clauses, in spec order
 */
record LockTargets(
    String spec,
    Optional<String> testClass,
    Map<Clause, DiscoveredTest> tests,
    List<LockRefusal> refused) {

  /** Finds the targets of a lock call. */
  static LockTargets find(
      final ProjectSnapshot snapshot,
      final List<ClauseVerdict> verdicts,
      final LockOptions options) {
    final String path = options.spec();
    final Map<Clause, DiscoveredTest> tests = new LinkedHashMap<>();
    final List<LockRefusal> refused = new ArrayList<>();
    Optional<String> testClass =
        Optional.ofNullable(snapshot.locks().get(path)).map(LockFile::testClass);
    for (final Clause clause : clauses(spec(snapshot, path), options)) {
      final ClauseVerdict verdict = verdict(verdicts, path, clause.id());
      final Optional<String> refusal = refusal(clause, verdict);
      if (refusal.isPresent()) {
        refused.add(new LockRefusal(clause.id(), refusal.get()));
        continue;
      }
      final String id = verdict.tests().getFirst();
      final DiscoveredTest test =
          snapshot
              .test(id)
              .orElseThrow(() -> new IllegalStateException("verdict names unknown test " + id));
      final String owner = topLevelClass(id);
      if (testClass.isEmpty()) {
        testClass = Optional.of(owner);
      }
      if (testClass.get().equals(owner)) {
        tests.put(clause, test);
      } else {
        refused.add(
            new LockRefusal(
                clause.id(), "test " + id + " is not in the spec's test class " + testClass.get()));
      }
    }
    return new LockTargets(path, testClass, tests, refused);
  }

  private static Spec spec(final ProjectSnapshot snapshot, final String path) {
    final ParsedSpec parsed =
        snapshot.parsed().stream()
            .filter(candidate -> candidate.path().equals(path))
            .findFirst()
            .orElseThrow(() -> EngineErrors.unknownTarget("no spec " + path));
    return parsed
        .spec()
        .orElseThrow(
            () -> EngineErrors.unknownTarget("spec " + path + " cannot be parsed; run lint"));
  }

  private static List<Clause> clauses(final Spec spec, final LockOptions options) {
    if (options.clause().isEmpty()) {
      return spec.clauses();
    }
    final ClauseId id = options.clause().get();
    return List.of(
        spec.clauses().stream()
            .filter(clause -> clause.id().equals(id))
            .findFirst()
            .orElseThrow(() ->
                EngineErrors.unknownTarget(
                    "spec " + options.spec() + " has no clause " + id.value())));
  }

  private static ClauseVerdict verdict(
      final List<ClauseVerdict> verdicts, final String spec, final ClauseId clause) {
    return verdicts.stream()
        .filter(verdict -> verdict.spec().equals(spec) && verdict.clause().equals(clause))
        .findFirst()
        .orElseThrow(() -> new IllegalStateException("no verdict for " + spec + " " + clause));
  }

  private static Optional<String> refusal(final Clause clause, final ClauseVerdict verdict) {
    if (verdict.state() == VerifyState.RENAME_PENDING) {
      return Optional.of(
          "the clause was renamed from "
              + clause.renamedFrom().map(ClauseId::value).orElse("another ID")
              + "; lock cannot migrate renames yet");
    }
    if (verdict.tests().isEmpty()) {
      return Optional.of("no managed test claims the clause");
    }
    if (verdict.tests().size() > 1) {
      return Optional.of(
          "several managed tests claim the clause: " + String.join(", ", verdict.tests()));
    }
    return Optional.empty();
  }

  /** The top-level class of a test ID: {@code a.Outer$Inner#m} belongs to {@code a.Outer}. */
  static String topLevelClass(final String testId) {
    final String className = testId.substring(0, testId.indexOf('#'));
    final int nested = className.indexOf('$');
    return nested < 0 ? className : className.substring(0, nested);
  }
}
