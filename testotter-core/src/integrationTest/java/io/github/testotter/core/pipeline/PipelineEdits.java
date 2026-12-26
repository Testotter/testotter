package io.github.testotter.core.pipeline;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.params.provider.Arguments;

/** Edits of the {@code refunds} fixture and the states each one flips (plan T4.4). */
final class PipelineEdits {

  static final String SPEC = "specs/refund.md";
  static final String MANAGED = "src/testotterTest/java/com/acme/RefundSpecTest.java";
  static final String ONE = "clause specs/refund.md REFUND-001";
  static final String TWO = "clause specs/refund.md REFUND-002";

  private PipelineEdits() {}

  /** An edit of the copied project. */
  @FunctionalInterface
  interface Edit {
    void apply(Path project) throws IOException;
  }

  static Stream<Arguments> edits() {
    return Stream.concat(inputEdits(), testEdits());
  }

  static Stream<Arguments> inputEdits() {
    return Stream.of(
        edit(
            "editing a clause",
            project ->
                FixtureProject.replace(
                    project,
                    SPEC,
                    "Then the full amount is refunded",
                    "Then all of it is refunded"),
            Map.of(ONE, VerifyState.SPEC_CHANGED)),
        edit(
            "editing a steering rule",
            project ->
                FixtureProject.replace(
                    project,
                    "testotter/steering/assertj.md",
                    "for all assertions.",
                    "for every assertion."),
            Map.of(ONE, VerifyState.INPUTS_CHANGED, TWO, VerifyState.INPUTS_CHANGED)),
        edit(
            "changing the subject API",
            project ->
                FixtureProject.replace(
                    project,
                    "src/main/java/com/acme/RefundService.java",
                    "int ageDays)",
                    "long ageDays)"),
            Map.of(ONE, VerifyState.INPUTS_CHANGED, TWO, VerifyState.INPUTS_CHANGED)));
  }

  static Stream<Arguments> testEdits() {
    return Stream.of(
        edit(
            "editing a managed test body",
            project ->
                FixtureProject.replace(project, MANAGED, "\"10.00\"), 10)", "\"10.00\"), 9)"),
            Map.of(ONE, VerifyState.TEST_EDITED)),
        edit(
            "editing the shared @BeforeEach",
            project ->
                FixtureProject.replace(
                    project, MANAGED, "new RefundService(30)", "new RefundService(31)"),
            Map.of(ONE, VerifyState.TEST_EDITED, TWO, VerifyState.TEST_EDITED)),
        edit(
            "reformatting the managed test",
            project ->
                FixtureProject.replace(
                    project,
                    MANAGED,
                    "        service = new RefundService(30);",
                    "service=new RefundService( 30 );"),
            Map.of()),
        edit(
            "deleting a managed test",
            project ->
                FixtureProject.replace(
                    project,
                    MANAGED,
                    "    @Test\n    @TestotterClause(\"REFUND-002\")",
                    "    @TestotterClause(\"REFUND-002\")"),
            Map.of(TWO, VerifyState.MISSING_TEST)),
        edit(
            "deleting a lock entry",
            project -> {
              final LockStore store = new LockStore(project);
              final LockFile lock = store.read(SPEC).orElseThrow();
              final Map<ClauseId, LockEntry> entries = new LinkedHashMap<>(lock.clauses());
              entries.remove(new ClauseId("REFUND-002"));
              store.write(LockFile.of(lock.spec(), lock.testClass(), lock.fixtureHash(), entries));
            },
            Map.of(TWO, VerifyState.TEST_EDITED)),
        edit(
            "adding a hand-written test outside the baseline",
            project ->
                FixtureProject.write(
                    project,
                    "src/test/java/com/acme/NewRefundTest.java",
                    """
                    package com.acme;

                    import org.junit.jupiter.api.Test;

                    class NewRefundTest {
                        @Test
                        void added() {}
                    }
                    """),
            Map.of("test com.acme.NewRefundTest#added", VerifyState.ORPHAN_NEW)));
  }

  static Arguments edit(
      final String name, final Edit edit, final Map<String, VerifyState> changes) {
    return Arguments.of(name, edit, changes);
  }
}
