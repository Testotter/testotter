package io.github.testotter.core.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.VerifyJson;
import io.github.testotter.core.verify.VerifyPolicy;
import io.github.testotter.core.verify.VerifyReport;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Sink failures never change an outcome unless the sink is required (LLD §23.6, §28). */
class ReportPublisherTest {

  private static final ReportDocument DOCUMENT = new ReportDocument("{}\n");

  private final List<String> warnings = new ArrayList<>();
  private final List<String> published = new ArrayList<>();

  /** A sink that records what it publishes, or fails. */
  private ReportSink sink(final String id, final Set<ReportKind> kinds, final boolean fails) {
    return new ReportSink() {
      @Override
      public String id() {
        return id;
      }

      @Override
      public String spiRange() {
        return "[0.1,1.0)";
      }

      @Override
      public Set<ReportKind> accepts() {
        return kinds;
      }

      @Override
      public void publish(final ReportKind kind, final ReportDocument document) {
        if (fails) {
          throw new IllegalStateException("disk full");
        }
        published.add(id + ":" + kind);
      }
    };
  }

  @Test
  void eachSinkGetsOnlyTheKindsItAccepts() {
    final ReportPublisher publisher =
        new ReportPublisher(
            List.of(
                sink("verify-only", Set.of(ReportKind.VERIFY), false),
                sink("all", Set.of(ReportKind.values()), false)),
            Set.of(),
            warnings::add);

    publisher.publish(ReportKind.COVERAGE, DOCUMENT);
    publisher.publish(ReportKind.VERIFY, DOCUMENT);

    assertThat(published).containsExactly("all:COVERAGE", "verify-only:VERIFY", "all:VERIFY");
    assertThat(warnings).isEmpty();
  }

  @Test
  void aFailingSinkIsAWarningAndTheOthersStillPublish() {
    final ReportPublisher publisher =
        new ReportPublisher(
            List.of(
                sink("broken", Set.of(ReportKind.COVERAGE), true),
                sink("json", Set.of(ReportKind.COVERAGE), false)),
            Set.of(),
            warnings::add);

    publisher.publish(ReportKind.COVERAGE, DOCUMENT);

    assertThat(warnings).containsExactly("report sink broken failed for COVERAGE: disk full");
    assertThat(published).containsExactly("json:COVERAGE");
  }

  @Test
  void aFailingSinkDoesNotChangeTheVerifyOutcome() {
    final VerifyReport report =
        VerifyReport.judge(
            new VerifyResult(
                List.of(
                    new ClauseVerdict(
                        "specs/a.md",
                        new ClauseId("REFUND-001"),
                        VerifyState.MISSING_TEST,
                        List.of(),
                        Optional.empty())),
                List.of(),
                List.of()),
            VerifyPolicy.defaults(),
            Clock.fixed(Instant.EPOCH, ZoneOffset.UTC));
    final boolean failed = report.failed();
    final ReportPublisher publisher =
        new ReportPublisher(
            List.of(sink("broken", Set.of(ReportKind.VERIFY), true)), Set.of(), warnings::add);

    publisher.publish(ReportKind.VERIFY, new ReportDocument(VerifyJson.toJson(report)));

    assertThat(report.failed()).isEqualTo(failed).isTrue();
    assertThat(warnings).hasSize(1);
  }

  @Test
  void aRequiredSinkStopsTheOperation() {
    final ReportPublisher publisher =
        new ReportPublisher(
            List.of(sink("audit", Set.of(ReportKind.VERIFY), true)),
            Set.of("audit"),
            warnings::add);

    assertThatThrownBy(() -> publisher.publish(ReportKind.VERIFY, DOCUMENT))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e -> assertThat(e.code()).isEqualTo(ReportPublisher.SINK_FAILED))
        .hasMessage("report sink audit failed for VERIFY: disk full")
        .hasCauseInstanceOf(IllegalStateException.class);
    assertThat(warnings).isEmpty();
  }
}
