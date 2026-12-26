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
import java.util.Optional;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

/** One scenario per verifier state (LLD §12.2, T4.1). */
final class StateScenarios {

  private StateScenarios() {}

  static Stream<Arguments> states() {
    return Stream.of(
        scenario("unchanged project", project -> {}, clause(ONE), VerifyState.IN_SYNC),
        scenario(
            "clause without a test",
            project -> project.tests.removeIf(t -> FIRST.equals(t.id())),
            clause(ONE),
            VerifyState.MISSING_TEST),
        scenario(
            "clause text changed",
            project -> project.clauseHashes.put(ONE, "sha256:new"),
            clause(ONE),
            VerifyState.SPEC_CHANGED),
        scenario(
            "inputs changed",
            project -> project.inputsHashes.put(ONE, "sha256:new"),
            clause(ONE),
            VerifyState.INPUTS_CHANGED),
        scenario(
            "test body edited",
            project -> project.testHashes.put(FIRST, "sha256:edited"),
            clause(ONE),
            VerifyState.TEST_EDITED),
        scenario(
            "test of a clause that no longer exists",
            project -> project.clauses.remove(TWO),
            test(CLASS + "#second"),
            VerifyState.CLAUSE_REMOVED),
        scenario(
            "renamed clause not migrated",
            project -> {
              project.clauses.remove(ONE);
              project.clause(
                  VerifyProject.clause(
                      new ClauseId("REFUND-003"), Optional.of(ONE), Optional.empty()));
            },
            clause(new ClauseId("REFUND-003")),
            VerifyState.RENAME_PENDING),
        scenario(
            "two tests claim a clause",
            project -> project.managed(CLASS + "#again", Optional.of(ONE)),
            clause(ONE),
            VerifyState.DUPLICATE_TEST),
        scenario(
            "hand-written test in the baseline",
            project -> {
              project.handWritten(LEGACY, LEGACY_FILE, Optional.empty());
              project.baseline.add(LEGACY);
            },
            test(LEGACY),
            VerifyState.ORPHAN_BASELINE),
        scenario(
            "hand-written test not in the baseline",
            project -> project.handWritten(LEGACY, LEGACY_FILE, Optional.empty()),
            test(LEGACY),
            VerifyState.ORPHAN_NEW),
        scenario(
            "hand-written test with @TestotterExempt",
            project -> project.handWritten(LEGACY, LEGACY_FILE, Optional.of("ops smoke test")),
            test(LEGACY),
            VerifyState.EXEMPT),
        scenario(
            "pending clause without a test",
            project -> {
              project.pendingEnabled = true;
              project.tests.removeIf(t -> FIRST.equals(t.id()));
              project.clause(
                  VerifyProject.clause(ONE, Optional.empty(), Optional.of(VerifyProject.PENDING)));
            },
            clause(ONE),
            VerifyState.PENDING));
  }
}
