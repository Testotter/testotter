package io.github.testotter.core.verify;

import static io.github.testotter.core.verify.Scenario.FIRST;
import static io.github.testotter.core.verify.Scenario.LEGACY;
import static io.github.testotter.core.verify.Scenario.LEGACY_FILE;
import static io.github.testotter.core.verify.Scenario.clause;
import static io.github.testotter.core.verify.Scenario.scenario;
import static io.github.testotter.core.verify.Scenario.test;
import static io.github.testotter.core.verify.VerifyProject.CLASS;
import static io.github.testotter.core.verify.VerifyProject.ONE;
import static io.github.testotter.core.verify.VerifyProject.TWO;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

/** Precedence, class ownership, pending and orphan scenarios (LLD §12.2, T4.1). */
final class EdgeScenarios {

  private EdgeScenarios() {}

  static Stream<Arguments> precedence() {
    return Stream.of(
        scenario(
            "edited test and changed spec: the edit wins",
            project -> {
              project.testHashes.put(FIRST, "sha256:edited");
              project.clauseHashes.put(ONE, "sha256:new");
            },
            clause(ONE),
            VerifyState.TEST_EDITED),
        scenario(
            "test class moved to another package",
            project -> {
              project.tests.clear();
              project.managed("com.acme.moved.RefundSpecTest#first", Optional.of(ONE));
              project.testHashes.put("com.acme.moved.RefundSpecTest#first", "sha256:test-" + FIRST);
            },
            clause(ONE),
            VerifyState.TEST_EDITED),
        scenario(
            "edited @BeforeEach: first clause",
            project -> project.currentFixtureHash = "sha256:edited",
            clause(ONE),
            VerifyState.TEST_EDITED),
        scenario(
            "edited @BeforeEach: second clause",
            project -> project.currentFixtureHash = "sha256:edited",
            clause(TWO),
            VerifyState.TEST_EDITED),
        scenario(
            "test of a clause without a lock entry",
            project -> project.lockEntries.remove(ONE),
            clause(ONE),
            VerifyState.TEST_EDITED),
        scenario(
            "spec without any lock file",
            project -> project.hasLock = false,
            clause(ONE),
            VerifyState.TEST_EDITED));
  }

  static Stream<Arguments> ownership() {
    return Stream.of(
        scenario(
            "managed test without @TestotterClause",
            project -> project.managed(CLASS + "#extra", Optional.empty()),
            test(CLASS + "#extra"),
            VerifyState.TEST_EDITED),
        scenario(
            "managed class whose spec does not exist",
            project ->
                project.test(
                    new DiscoveredTest(
                        "com.acme.OtherSpecTest#a",
                        VerifyProject.MANAGED_FILE,
                        new SourceRange(1, 1),
                        true,
                        Optional.of(ONE),
                        Optional.of("specs/other.md"),
                        Optional.empty(),
                        Optional.empty())),
            test("com.acme.OtherSpecTest#a"),
            VerifyState.TEST_EDITED),
        scenario(
            "managed class without @TestotterSpec",
            project ->
                project.test(
                    new DiscoveredTest(
                        "com.acme.LooseTest#a",
                        VerifyProject.MANAGED_FILE,
                        new SourceRange(1, 1),
                        true,
                        Optional.of(ONE),
                        Optional.empty(),
                        Optional.empty(),
                        Optional.empty())),
            test("com.acme.LooseTest#a"),
            VerifyState.TEST_EDITED),
        scenario(
            "second managed class for the same spec",
            project -> project.managed("com.acme.CopySpecTest#first", Optional.of(ONE)),
            test("com.acme.CopySpecTest#first"),
            VerifyState.TEST_EDITED),
        scenario(
            "the lock's class wins over an earlier class for the spec",
            project ->
                project.tests.add(
                    0, Scenario.copyOf(project.tests.get(0), "com.acme.EarlySpecTest#first")),
            clause(ONE),
            VerifyState.IN_SYNC),
        scenario(
            "nested test class belongs to its top-level class",
            project -> {
              project.tests.removeIf(t -> FIRST.equals(t.id()));
              project.managed(CLASS + "$Window#first", Optional.of(ONE));
              project.lock(ONE, CLASS + "$Window#first");
            },
            clause(ONE),
            VerifyState.IN_SYNC));
  }

  static Stream<Arguments> pending() {
    return Stream.of(
        scenario(
            "in-sync red test of a pending clause",
            project -> {
              project.pendingEnabled = true;
              project.specPending = Optional.of(VerifyProject.PENDING);
              project.tests.removeIf(t -> FIRST.equals(t.id()));
              project.test(Scenario.pendingTest(FIRST, ONE));
            },
            clause(ONE),
            VerifyState.PENDING),
        scenario(
            "pending clause with a green in-sync test",
            project -> {
              project.pendingEnabled = true;
              project.specPending = Optional.of(VerifyProject.PENDING);
            },
            clause(ONE),
            VerifyState.IN_SYNC),
        scenario(
            "pending disabled: a missing test is missing",
            project -> {
              project.tests.removeIf(t -> FIRST.equals(t.id()));
              project.specPending = Optional.of(VerifyProject.PENDING);
            },
            clause(ONE),
            VerifyState.MISSING_TEST),
        scenario(
            "pending disabled: a red test is in sync",
            project -> {
              project.tests.removeIf(t -> FIRST.equals(t.id()));
              project.test(Scenario.pendingTest(FIRST, ONE));
              project.specPending = Optional.of(VerifyProject.PENDING);
            },
            clause(ONE),
            VerifyState.IN_SYNC));
  }

  static Stream<Arguments> orphans() {
    return Stream.of(
        scenario(
            "hand-written test excluded by glob",
            project -> {
              project.handWritten(
                  "com.acme.arch.RulesTest#layers",
                  "src/test/java/com/acme/arch/RulesTest.java",
                  Optional.empty());
              project.excludes.add("**/arch/**");
            },
            test("com.acme.arch.RulesTest#layers"),
            VerifyState.EXEMPT),
        scenario(
            "exempt wins over the baseline",
            project -> {
              project.handWritten(LEGACY, LEGACY_FILE, Optional.of("reason"));
              project.baseline.add(LEGACY);
            },
            test(LEGACY),
            VerifyState.EXEMPT),
        scenario(
            "no baseline file",
            project -> {
              project.hasBaseline = false;
              project.handWritten(LEGACY, LEGACY_FILE, Optional.empty());
            },
            test(LEGACY),
            VerifyState.ORPHAN_NEW),
        scenario(
            "renamed clause whose old ID has no lock entry",
            project -> {
              project.clause(
                  VerifyProject.clause(
                      new ClauseId("REFUND-004"),
                      Optional.of(new ClauseId("REFUND-099")),
                      Optional.empty()));
            },
            clause(new ClauseId("REFUND-004")),
            VerifyState.MISSING_TEST),
        scenario(
            "renamed clause that already has a lock entry",
            project ->
                project.clause(VerifyProject.clause(TWO, Optional.of(ONE), Optional.empty())),
            clause(TWO),
            VerifyState.IN_SYNC));
  }
}
