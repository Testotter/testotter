package io.github.testotter.tck.trivial;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.tck.AuditSinkContract;
import io.github.testotter.tck.ExtensionContract;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** The generic checks reject extensions that break the extension rules. */
// These tests call the contract checks directly to prove that each one fails on a broken extension.
@SuppressWarnings("JUnitMethodInvoked")
class ExtensionContractTest {

  private static ExtensionContract<AuditSink> contractFor(final Broken extension) {
    return new AuditSinkContract() {
      @Override
      protected AuditSink extension() {
        return extension;
      }

      @Override
      protected String written(final AuditSink sink) {
        return "";
      }
    };
  }

  @ParameterizedTest
  @ValueSource(strings = {"", "Audit", "audit_sink", "-audit", "audit-", "audit--sink", "1audit"})
  void rejectsIdsThatAreNotKebabCase(final String id) {
    assertThatThrownBy(() -> contractFor(new Broken(id, "[0.1,1.0)", false)).idIsKebabCase())
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("extension id");
  }

  @Test
  void rejectsUnparseableSpiRange() {
    assertThatThrownBy(() -> contractFor(new Broken("audit", "0.1+", false)).spiRangeIsParseable())
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("spiRange 0.1+");
  }

  @Test
  void rejectsInitThatNeedsSettings() {
    assertThatThrownBy(
            () -> contractFor(new Broken("audit", "[0.1,1.0)", true)).initToleratesEmptySettings())
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("init with empty settings");
  }

  private record Broken(String id, String spiRange, boolean needsSettings) implements AuditSink {
    @Override
    public void init(final ExtensionContext context) {
      if (needsSettings && context.settings().isEmpty()) {
        throw new IllegalStateException("bucket is required");
      }
    }

    @Override
    public void record(final AuditRecord record) {
      // Never called by the generic checks.
    }
  }
}
