package io.github.testotter.tck.trivial;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.tck.AuditSinkContract;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link AuditSinkContract} fails broken extensions. */
// These tests call the contract checks directly to prove that each one fails on a broken extension.
@SuppressWarnings("JUnitMethodInvoked")
class AuditContractFailureTest {

  @Test
  void aSinkWritingOutOfOrderFails() {
    final AuditSinkContract contract =
        audit(
            new TrivialAuditSinkTest.MemoryAuditSink() {
              @Override
              public void record(final AuditRecord record) {
                lines.add(0, record.clauseIds() + "\n");
              }
            });

    assertThatThrownBy(contract::recordsAreWrittenInOrder).isInstanceOf(AssertionError.class);
  }

  @Test
  void aSinkWritingNothingFails() {
    final AuditSinkContract contract =
        audit(
            new TrivialAuditSinkTest.MemoryAuditSink() {
              @Override
              public void record(final AuditRecord record) {
                // Loses every record.
              }
            });

    assertThatThrownBy(contract::recordsAreWrittenInOrder).isInstanceOf(AssertionError.class);
  }

  @Test
  void aSinkWritingContextBodiesFails(@TempDir final Path dir) {
    final AuditSinkContract contract =
        audit(
            new TrivialAuditSinkTest.MemoryAuditSink() {
              @Override
              public void record(final AuditRecord record) {
                for (final String file : record.contextFiles()) {
                  try {
                    lines.add(Files.readString(Path.of(file), StandardCharsets.UTF_8));
                  } catch (IOException e) {
                    throw new UncheckedIOException(e);
                  }
                }
              }
            });

    assertThatThrownBy(() -> contract.contextFileBodiesAreNotWritten(dir))
        .isInstanceOf(AssertionError.class);
  }

  private static AuditSinkContract audit(final TrivialAuditSinkTest.MemoryAuditSink sink) {
    return new AuditSinkContract() {
      @Override
      protected AuditSink extension() {
        return sink;
      }

      @Override
      protected String written(final AuditSink written) {
        return String.join("", sink.lines);
      }
    };
  }
}
