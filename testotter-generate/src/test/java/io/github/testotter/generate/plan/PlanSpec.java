package io.github.testotter.generate.plan;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.Pending;
import io.github.testotter.model.SourceRange;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** One spec of a {@link PlanProject}, its lock entries and its managed test class. */
// A fixture builder: one method per verifier state.
@SuppressWarnings("PMD.TooManyMethods")
final class PlanSpec {

  final String path;
  final String testClass;
  String lockedClass;
  final Map<ClauseId, LockEntry> entries = new LinkedHashMap<>();
  private final PlanProject project;
  private final Map<ClauseId, Clause> clauses = new LinkedHashMap<>();
  private final Map<ClauseId, String> clauseHashes = new HashMap<>();
  private final Map<ClauseId, String> inputsHashes = new HashMap<>();

  PlanSpec(final PlanProject project, final String path) {
    this.project = project;
    this.path = path;
    final String name = path.replace("specs/", "").replace(".md", "").replace('/', '_');
    this.testClass =
        "com.acme." + Character.toUpperCase(name.charAt(0)) + name.substring(1) + "SpecTest";
    this.lockedClass = testClass;
  }

  Path file(final String className) {
    return PlanProject.DIR.resolve(
        "src/testotterTest/java/" + className.replace('.', '/') + ".java");
  }

  PlanSpec clause(
      final String id, final Optional<String> renamedFrom, final Optional<Pending> pending) {
    final ClauseId clause = PlanProject.id(id);
    clauses.put(
        clause,
        new Clause(
            clause,
            "title " + id,
            List.of(),
            Optional.empty(),
            List.of(),
            renamedFrom.map(PlanProject::id),
            pending,
            new SourceRange(1, 2),
            Map.of()));
    clauseHashes.put(clause, "sha256:clause-" + id);
    inputsHashes.put(clause, "sha256:inputs-" + id);
    return this;
  }

  String test(final String clause, final String method) {
    return test(testClass, clause, method, Optional.empty());
  }

  String test(
      final String className,
      final String clause,
      final String method,
      final Optional<Pending> pending) {
    final String testId = className + "#" + method;
    final Path file = file(className);
    project.tests.add(
        new DiscoveredTest(
            testId,
            file,
            new SourceRange(3, 4),
            true,
            Optional.of(PlanProject.id(clause)),
            Optional.of(path),
            Optional.empty(),
            pending));
    project.testHashes.put(testId, "sha256:test-" + testId);
    project.fixtureHashes.put(file, "sha256:fixture");
    return testId;
  }

  PlanSpec lock(final String clause, final String testId) {
    entries.put(
        PlanProject.id(clause),
        new LockEntry(
            "sha256:clause-" + clause,
            "sha256:inputs-" + clause,
            testId,
            "sha256:test-" + testId,
            List.of(),
            List.of(),
            new Provenance(
                "scripted", "m", "junit-unit@1", "s", "s", "s", false, Instant.EPOCH, "0.2.0"),
            Optional.empty()));
    return this;
  }

  PlanSpec inSync(final String clause) {
    clause(clause, Optional.empty(), Optional.empty());
    return lock(clause, test(clause, method(clause)));
  }

  PlanSpec missing(final String clause) {
    return clause(clause, Optional.empty(), Optional.empty());
  }

  PlanSpec specChanged(final String clause) {
    inSync(clause);
    clauseHashes.put(PlanProject.id(clause), "sha256:changed");
    return this;
  }

  PlanSpec inputsChanged(final String clause) {
    inSync(clause);
    inputsHashes.put(PlanProject.id(clause), "sha256:changed");
    return this;
  }

  PlanSpec testEdited(final String clause) {
    inSync(clause);
    project.testHashes.put(testClass + "#" + method(clause), "sha256:edited");
    return this;
  }

  PlanSpec duplicate(final String clause) {
    clause(clause, Optional.empty(), Optional.empty());
    test(clause, method(clause) + "A");
    test(clause, method(clause) + "B");
    return this;
  }

  PlanSpec pending(final String clause) {
    return clause(clause, Optional.empty(), Optional.of(PlanProject.PENDING));
  }

  PlanSpec pendingWithTest(final String clause) {
    clause(clause, Optional.empty(), Optional.of(PlanProject.PENDING));
    return lock(clause, test(testClass, clause, method(clause), Optional.of(PlanProject.PENDING)));
  }

  PlanSpec renamed(final String clause, final String from) {
    clause(clause, Optional.of(from), Optional.empty());
    return lock(from, test(from, method(from)));
  }

  PlanSpec removed(final String clause) {
    test(clause, method(clause));
    return this;
  }

  private static String method(final String clause) {
    return "clause" + clause.replace("-", "");
  }

  CurrentSpec current() {
    return new CurrentSpec(
        new Spec(
            Path.of(path),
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
            Optional.empty(),
            List.copyOf(clauses.values())),
        clauseHashes,
        inputsHashes);
  }
}
