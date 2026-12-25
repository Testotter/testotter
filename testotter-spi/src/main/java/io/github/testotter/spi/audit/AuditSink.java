package io.github.testotter.spi.audit;

import io.github.testotter.spi.TestotterExtension;

/** Records every agent call (LLD §28.2). Records never contain prompt bodies or credentials. */
public interface AuditSink extends TestotterExtension {

  /**
   * Records one agent call.
   *
   * @param record the audit record
   */
  void record(AuditRecord record);
}
