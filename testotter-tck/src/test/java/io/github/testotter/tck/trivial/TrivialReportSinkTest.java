package io.github.testotter.tck.trivial;

import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import io.github.testotter.tck.ReportSinkContract;
import java.util.Set;

/** A trivial report sink passes {@link ReportSinkContract}. */
class TrivialReportSinkTest extends ReportSinkContract {

  @Override
  protected ReportSink extension() {
    return new Trivial();
  }

  private static final class Trivial implements ReportSink {
    @Override
    public String id() {
      return "trivial-report-sink";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public Set<ReportKind> accepts() {
      return Set.of();
    }

    @Override
    public void publish(final ReportKind kind, final ReportDocument document) {
      // Accepts no kind, so there is nothing to publish.
    }
  }
}
