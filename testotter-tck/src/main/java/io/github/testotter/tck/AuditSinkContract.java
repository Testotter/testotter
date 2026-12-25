package io.github.testotter.tck;

import io.github.testotter.spi.audit.AuditSink;

/**
 * Contract for a {@link AuditSink} (LLD §29). For now it holds only the generic checks of {@link
 * ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class AuditSinkContract extends ExtensionContract<AuditSink> {

  /** Creates the contract. */
  protected AuditSinkContract() {
    super();
  }

  /**
   * Returns the audit sink under test.
   *
   * @return the audit sink under test
   */
  @Override
  protected abstract AuditSink extension();
}
