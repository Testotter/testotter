package io.github.testotter.gradle;

import org.gradle.api.GradleException;

/**
 * Fails {@code testotterLint} or {@code testotterVerify} (LLD §12.4); the message is the console
 * report, with the counts per failing state and the fix of each problem.
 */
public class TestotterVerificationException extends GradleException {

  private static final long serialVersionUID = 1L;

  /**
   * Creates the exception.
   *
   * @param report the console report
   */
  public TestotterVerificationException(final String report) {
    super(report);
  }
}
