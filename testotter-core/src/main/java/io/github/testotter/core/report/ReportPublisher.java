package io.github.testotter.core.report;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.report.ReportKind;
import io.github.testotter.spi.report.ReportSink;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Routes a report to every sink that accepts its kind (LLD §23.6). A failing sink is reported as a
 * warning and does not change the outcome of the operation, unless its settings mark it {@code
 * required} (§28).
 */
public final class ReportPublisher {

  /** A report sink marked {@code required} failed. */
  public static final String SINK_FAILED = "TOE-504";

  private final List<ReportSink> sinks;
  private final Set<String> required;
  private final Consumer<String> warnings;

  /**
   * Creates a publisher.
   *
   * @param sinks the sinks, in the order they publish
   * @param required the IDs of the sinks whose failure stops the operation
   * @param warnings receives one message per failed sink that is not required
   */
  public ReportPublisher(
      final List<ReportSink> sinks, final Set<String> required, final Consumer<String> warnings) {
    this.sinks = List.copyOf(sinks);
    this.required = Set.copyOf(required);
    this.warnings = Objects.requireNonNull(warnings, "warnings");
  }

  /**
   * Publishes a report to every sink that accepts its kind.
   *
   * @param kind the report kind
   * @param document the report
   * @throws TestotterException {@code TOE-504} if a required sink fails
   */
  public void publish(final ReportKind kind, final ReportDocument document) {
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(document, "document");
    for (final ReportSink sink : sinks) {
      if (sink.accepts().contains(kind)) {
        publish(sink, kind, document);
      }
    }
  }

  @SuppressWarnings("PMD.AvoidCatchingGenericException") // isolates any sink failure (§23.6)
  private void publish(
      final ReportSink sink, final ReportKind kind, final ReportDocument document) {
    try {
      sink.publish(kind, document);
    } catch (RuntimeException e) {
      final String message =
          "report sink " + sink.id() + " failed for " + kind + ": " + e.getMessage();
      if (required.contains(sink.id())) {
        throw new TestotterException(
            SINK_FAILED,
            message,
            "fix the sink, or remove `required: true` from extensions." + sink.id() + ".settings",
            e);
      }
      warnings.accept(message);
    }
  }
}
