package io.github.testotter.tck.trivial;

import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.tck.AuditSinkContract;
import java.util.ArrayList;
import java.util.List;

/** A trivial audit sink that keeps its records in memory passes {@link AuditSinkContract}. */
class TrivialAuditSinkTest extends AuditSinkContract {

  @Override
  protected AuditSink extension() {
    return new MemoryAuditSink();
  }

  @Override
  protected String written(final AuditSink sink) {
    return String.join("", ((MemoryAuditSink) sink).lines);
  }

  /** Writes each record's clauses and context files, one line per record. */
  static class MemoryAuditSink implements AuditSink {
    final List<String> lines = new ArrayList<>();

    @Override
    public String id() {
      return "trivial-audit-sink";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public void record(final AuditRecord record) {
      lines.add(record.clauseIds() + " " + record.contextFiles() + "\n");
    }
  }
}
