package io.github.testotter.core.verify;

import io.github.testotter.core.lock.Baseline;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.spec.Glob;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/**
 * The verifier state machine (LLD §12.2): compares specs, locks, the baseline and the discovered
 * tests and gives every clause and every test outside a clause a {@link VerifyState}. Pure and
 * deterministic: it reads no files and calls no adapter.
 */
public final class Verifier {

  private final VerifyInput input;
  private final List<ClauseVerdict> clauses = new ArrayList<>();
  private final Map<String, TestVerdict> testVerdicts = new HashMap<>();

  private Verifier(final VerifyInput input) {
    this.input = input;
  }

  /**
   * Verifies a project.
   *
   * @param input the specs, locks, baseline, discovered tests and current hashes
   * @return the clause verdicts, the test verdicts and the baseline entries that can go
   * @throws IllegalArgumentException if an exclude glob is invalid
   */
  public static VerifyResult verify(final VerifyInput input) {
    return new Verifier(input).run();
  }

  private VerifyResult run() {
    final Map<String, CurrentSpec> specs = new LinkedHashMap<>();
    input.specs().stream()
        .sorted(Comparator.comparing(CurrentSpec::path))
        .forEach(spec -> specs.put(spec.path(), spec));
    final Map<String, List<List<DiscoveredTest>>> classesBySpec = new HashMap<>();
    for (final List<DiscoveredTest> testClass : managedClasses()) {
      final Optional<String> spec = testClass.get(0).specPath().filter(specs::containsKey);
      if (spec.isPresent()) {
        classesBySpec.computeIfAbsent(spec.get(), key -> new ArrayList<>()).add(testClass);
      } else {
        testClass.forEach(test -> report(test, VerifyState.TEST_EDITED));
      }
    }
    specs
        .values()
        .forEach(spec -> verifySpec(spec, classesBySpec.getOrDefault(spec.path(), List.of())));
    final Set<String> handWritten = verifyHandWritten();
    final List<TestVerdict> tests = new ArrayList<>();
    for (final DiscoveredTest test : input.tests()) {
      final TestVerdict verdict = testVerdicts.remove(test.id());
      if (verdict != null) {
        tests.add(verdict);
      }
    }
    final Set<String> canShrink =
        new TreeSet<>(input.baseline().map(Baseline::tests).orElse(new TreeSet<>()));
    canShrink.removeAll(handWritten);
    return new VerifyResult(clauses, tests, List.copyOf(canShrink));
  }

  /** Managed tests grouped by top-level class, in discovery order. */
  private List<List<DiscoveredTest>> managedClasses() {
    final Map<String, List<DiscoveredTest>> byClass = new LinkedHashMap<>();
    for (final DiscoveredTest test : input.tests()) {
      if (test.managed()) {
        byClass.computeIfAbsent(topLevelClass(test.id()), key -> new ArrayList<>()).add(test);
      }
    }
    return List.copyOf(byClass.values());
  }

  private void verifySpec(final CurrentSpec current, final List<List<DiscoveredTest>> classes) {
    final Optional<LockFile> lock = Optional.ofNullable(input.locks().get(current.path()));
    final List<DiscoveredTest> managed = managedClass(classes, lock);
    for (final List<DiscoveredTest> other : classes) {
      if (!other.equals(managed)) {
        other.forEach(test -> report(test, VerifyState.TEST_EDITED));
      }
    }
    final SpecVerifier spec = new SpecVerifier(input, current, lock, managed);
    clauses.addAll(spec.clauses());
    spec.testStates().forEach(this::report);
  }

  /** The class named by the lock, else the first class with the spec, else none. */
  private static List<DiscoveredTest> managedClass(
      final List<List<DiscoveredTest>> classes, final Optional<LockFile> lock) {
    return classes.stream()
        .filter(testClass ->
            lock.filter(file -> file.testClass().equals(topLevelClass(testClass.get(0).id())))
                .isPresent())
        .findFirst()
        .or(() -> classes.stream().findFirst())
        .orElse(List.of());
  }

  /** States of the hand-written tests; returns their IDs. */
  private Set<String> verifyHandWritten() {
    final List<Glob> excludes = input.orphanExcludes().stream().map(Glob::compile).toList();
    final Path projectDir = input.projectDir().toAbsolutePath().normalize();
    final Set<String> ids = new HashSet<>();
    for (final DiscoveredTest test : input.tests()) {
      if (!test.managed()) {
        ids.add(test.id());
        final String file =
            projectDir
                .relativize(test.file().toAbsolutePath().normalize())
                .toString()
                .replace('\\', '/');
        final VerifyState state;
        if (test.exemptReason().isPresent()) {
          state = VerifyState.EXEMPT;
        } else if (input.baseline().filter(b -> b.contains(test.id())).isPresent()) {
          state = VerifyState.ORPHAN_BASELINE;
        } else if (excludes.stream().anyMatch(glob -> glob.matches(file))) {
          state = VerifyState.EXEMPT;
        } else {
          state = VerifyState.ORPHAN_NEW;
        }
        report(test, state);
      }
    }
    return ids;
  }

  private void report(final DiscoveredTest test, final VerifyState state) {
    testVerdicts.put(
        test.id(),
        new TestVerdict(test.id(), state, test.managed(), test.specPath(), test.clause()));
  }

  /** {@code a.b.Outer$Inner#method} → {@code a.b.Outer}. */
  static String topLevelClass(final String testId) {
    final String className = testId.split("#", 2)[0];
    final int dollar = className.indexOf('$');
    return dollar < 0 ? className : className.substring(0, dollar);
  }
}
