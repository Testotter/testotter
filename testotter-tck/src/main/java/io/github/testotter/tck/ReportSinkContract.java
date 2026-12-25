package io.github.testotter.tck;

import io.github.testotter.spi.report.ReportSink;

/**
 * Contract for a {@link ReportSink} (LLD §29). For now it holds only the generic checks of {@link
 * ExtensionContract}; the SPI-specific checks follow with the first built-in implementation.
 */
public abstract class ReportSinkContract extends ExtensionContract<ReportSink> {

  /** Creates the contract. */
  protected ReportSinkContract() {
    super();
  }

  /**
   * Returns the report sink under test.
   *
   * @return the report sink under test
   */
  @Override
  protected abstract ReportSink extension();
}
