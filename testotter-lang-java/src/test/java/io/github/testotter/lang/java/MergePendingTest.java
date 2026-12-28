package io.github.testotter.lang.java;

import static io.github.testotter.lang.java.MergeTest.EXISTING;
import static io.github.testotter.lang.java.MergeTest.FILE;
import static io.github.testotter.lang.java.MergeTest.FIRST;
import static io.github.testotter.lang.java.MergeTest.NEW_SECOND;
import static io.github.testotter.lang.java.MergeTest.SECOND;
import static io.github.testotter.lang.java.MergeTest.SERVICE;
import static io.github.testotter.lang.java.MergeTest.generated;
import static io.github.testotter.lang.java.MergeTest.lines;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.MergeRequest;
import io.github.testotter.spi.lang.MergeResult;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Pending annotations and removed clauses in a merge (LLD §5.5, §10.6). */
class MergePendingTest {

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  @Test
  void pendingTargetsGetTheAnnotationFromTheSpec() {
    final MergeResult result =
        adapter.merge(
            new MergeRequest(
                FILE,
                Optional.of(EXISTING),
                Optional.of(generated(SERVICE, NEW_SECOND)),
                List.of(SECOND),
                List.of(),
                Map.of(SECOND, new Pending("PAY-1 \"q\"", LocalDate.parse("2027-01-31"))),
                List.of()));

    assertThat(result.source().orElseThrow())
        .contains("import io.github.testotter.junit.TestotterPending;")
        .contains(
            lines(
                "  @TestotterPending(ticket = \"PAY-1 \\\"q\\\"\", until = \"2027-01-31\")",
                "  @Test",
                "  @TestotterClause(\"REFUND-002\")"));
  }

  @Test
  void aPendingAnnotationOfTheAgentIsReplaced() {
    final String annotated =
        "@TestotterPending(ticket = \"x\", until = \"2020-01-01\") " + NEW_SECOND;
    final MergeResult result =
        adapter.merge(
            new MergeRequest(
                FILE,
                Optional.empty(),
                Optional.of(generated(SERVICE, annotated)),
                List.of(SECOND),
                List.of(),
                Map.of(SECOND, new Pending("PAY-1", LocalDate.parse("2027-01-31"))),
                List.of()));

    assertThat(result.source().orElseThrow())
        .contains("@TestotterPending(ticket = \"PAY-1\", until = \"2027-01-31\")")
        .doesNotContain("2020-01-01");
  }

  @Test
  void resolvedClausesLoseTheirPendingAnnotation() {
    final String pending =
        EXISTING
            .replace(
                lines("import io.github.testotter.junit.TestotterClause;"),
                lines(
                    "import io.github.testotter.junit.TestotterClause;",
                    "import io.github.testotter.junit.TestotterPending;"))
            .replace(
                lines("  @Test", "  @TestotterClause(\"REFUND-002\")"),
                lines(
                    "  @TestotterPending(ticket = \"PAY-1\", until = \"2027-01-31\")",
                    "  @Test",
                    "  @TestotterClause(\"REFUND-002\")"));
    final MergeResult result =
        adapter.merge(
            new MergeRequest(
                FILE,
                Optional.of(pending),
                Optional.empty(),
                List.of(),
                List.of(),
                Map.of(),
                List.of(FIRST, SECOND)));

    assertThat(result.source()).contains(EXISTING);
  }

  @Test
  void removedClausesLoseTheirMethodAndTheLastOneTheFile() {
    final MergeResult one =
        adapter.merge(
            new MergeRequest(
                FILE,
                Optional.of(EXISTING),
                Optional.empty(),
                List.of(),
                List.of(FIRST),
                Map.of(),
                List.of()));
    final MergeResult both =
        adapter.merge(
            new MergeRequest(
                FILE,
                Optional.of(EXISTING),
                Optional.empty(),
                List.of(),
                List.of(FIRST, SECOND),
                Map.of(),
                List.of()));

    assertThat(one.source().orElseThrow())
        .doesNotContain("fullRefundInsideTheWindow")
        .doesNotContain("Inside the window")
        .contains("noRefundAfterTheWindow");
    assertThat(one.tests()).containsOnlyKeys(SECOND);
    assertThat(both.source()).isEmpty();
    assertThat(both.problems()).isEmpty();
  }
}
