package io.github.testotter.engine.audit;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.function.Consumer;

/**
 * Passes every audit record to every audit sink, in order (LLD §28.2). A failing sink is reported
 * as a warning, unless its settings mark it {@code required}: then the operation stops.
 */
public final class AuditLog {

  /** An audit sink marked {@code required} failed. */
  public static final String SINK_FAILED = "TOE-402";

  private final List<AuditSink> sinks;
  private final Set<String> required;
  private final Consumer<String> warnings;

  /**
   * Creates the log.
   *
   * @param sinks the sinks, in the order they record
   * @param required the IDs of the sinks whose failure stops the operation
   * @param warnings receives one message per failed sink that is not required
   */
  public AuditLog(
      final List<AuditSink> sinks, final Set<String> required, final Consumer<String> warnings) {
    this.sinks = List.copyOf(sinks);
    this.required = Set.copyOf(required);
    this.warnings = Objects.requireNonNull(warnings, "warnings");
  }

  /**
   * Records one agent call or policy denial in every sink.
   *
   * @param record the record
   * @throws TestotterException {@code TOE-402} if a required sink fails; the sinks before it have
   *     recorded, the sinks after it have not
   */
  public void record(final AuditRecord record) {
    Objects.requireNonNull(record, "record");
    sinks.forEach(sink -> record(sink, record));
  }

  @SuppressWarnings("PMD.AvoidCatchingGenericException") // isolates any sink failure (§28.2)
  private void record(final AuditSink sink, final AuditRecord record) {
    try {
      sink.record(record);
    } catch (RuntimeException e) {
      final String message = "audit sink " + sink.id() + " failed: " + e.getMessage();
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
