package io.github.testotter.spi.lang;

import java.util.List;

/**
 * Result of running tests in process (LLD §9.5).
 *
 * @param outcomes one outcome per selected test
 */
public record TestRunResult(List<TestOutcome> outcomes) {

  /** Copies the outcomes. */
  public TestRunResult {
    outcomes = List.copyOf(outcomes);
  }
}
