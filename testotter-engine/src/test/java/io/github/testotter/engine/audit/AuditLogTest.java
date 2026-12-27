package io.github.testotter.engine.audit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class AuditLogTest {

  private final List<String> warnings = new ArrayList<>();
  private final Recording first = new Recording("first");
  private final Recording last = new Recording("last");

  @Test
  void everySinkRecordsInOrder() {
    new AuditLog(List.of(first, last), Set.of(), warnings::add)
        .record(AuditRecords.accepted("refund.full"));

    assertThat(first.records).containsExactly(AuditRecords.accepted("refund.full"));
    assertThat(last.records).containsExactly(AuditRecords.accepted("refund.full"));
    assertThat(warnings).isEmpty();
  }

  @Test
  void aFailingSinkIsAWarning() {
    new AuditLog(List.of(new Failing("flaky"), last), Set.of(), warnings::add)
        .record(AuditRecords.accepted("refund.full"));

    assertThat(warnings).containsExactly("audit sink flaky failed: disk full");
    assertThat(last.records).hasSize(1);
  }

  @Test
  void aFailingRequiredSinkStopsTheOperation() {
    final AuditLog log =
        new AuditLog(
            List.of(first, new Failing("org-audit"), last), Set.of("org-audit"), warnings::add);

    assertThatThrownBy(() -> log.record(AuditRecords.accepted("refund.full")))
        .isInstanceOfSatisfying(
            TestotterException.class,
            e -> {
              assertThat(e.code()).isEqualTo("TOE-402");
              assertThat(e.getMessage()).contains("audit sink org-audit failed: disk full");
              assertThat(e.hint()).contains("extensions.org-audit.settings");
              assertThat(e.getCause()).hasMessage("disk full");
            });
    assertThat(first.records).hasSize(1);
    assertThat(last.records).isEmpty();
    assertThat(warnings).isEmpty();
  }

  private static class Recording implements AuditSink {
    final List<AuditRecord> records = new ArrayList<>();
    private final String id;

    Recording(final String id) {
      this.id = id;
    }

    @Override
    public String id() {
      return id;
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public void record(final AuditRecord record) {
      records.add(record);
    }
  }

  private static final class Failing extends Recording {
    Failing(final String id) {
      super(id);
    }

    @Override
    public void record(final AuditRecord record) {
      throw new IllegalStateException("disk full");
    }
  }
}
