package io.github.testotter.tck.trivial;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import io.github.testotter.tck.ReportSinkContract;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Runs the contract on a sink that accepts every kind and records what it publishes. */
class RecordingReportSinkTest extends ReportSinkContract {

  private final Map<ReportKind, String> recorded = new EnumMap<>(ReportKind.class);

  @Override
  protected ReportSink extension() {
    return new ReportSink() {
      @Override
      public String id() {
        return "recording-report-sink";
      }

      @Override
      public String spiRange() {
        return "[0.1,1.0)";
      }

      @Override
      public Set<ReportKind> accepts() {
        return EnumSet.allOf(ReportKind.class);
      }

      @Override
      public void publish(final ReportKind kind, final ReportDocument document) {
        recorded.put(kind, document.json());
      }
    };
  }

  @Test
  void theDefaultDocumentsAreTheCoreFormats() {
    assertThat(document(ReportKind.COVERAGE).json()).contains("\"testotterCoverage\" : 1");
    assertThat(document(ReportKind.VERIFY).json()).contains("\"format\" : 1");
    assertThat(document(ReportKind.LINT).json()).isNotBlank();
    assertThat(document(ReportKind.GENERATE).json()).isEqualTo("{}\n");
  }

  @Test
  void theSinkRecordsWhatItIsGiven() {
    extension().publish(ReportKind.LINT, new ReportDocument("{}"));

    assertThat(recorded).containsEntry(ReportKind.LINT, "{}");
  }
}
