package io.github.testotter.tck.trivial;

import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.tck.AuditSinkContract;

/** A trivial audit sink passes {@link AuditSinkContract}. */
class TrivialAuditSinkTest extends AuditSinkContract {

  @Override
  protected AuditSink extension() {
    return new Trivial();
  }

  private static final class Trivial implements AuditSink {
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
      // Discards every record.
    }
  }
}
