package io.github.testotter.spi.report;

import io.github.testotter.spi.TestotterExtension;
import java.util.Set;

/**
 * Publishes reports (LLD §23.6). A failing sink is logged and never changes the outcome of an
 * operation.
 */
public interface ReportSink extends TestotterExtension {

  /**
   * Returns the report kinds this sink accepts.
   *
   * @return the kinds
   */
  Set<ReportKind> accepts();

  /**
   * Publishes one report.
   *
   * @param kind the report kind
   * @param document the report, the same JSON as written under {@code build/testotter/}
   */
  void publish(ReportKind kind, ReportDocument document);
}
