package io.github.testotter.engine.fixtures;

import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import java.util.EnumSet;
import java.util.Set;

/** A report sink that always fails. */
public final class BrokenReportSink implements ReportSink {

  @Override
  public String id() {
    return "broken-sink";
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
    throw new IllegalStateException("dashboard unavailable");
  }
}
