package io.github.testotter.generate.orchestrate;

import io.github.testotter.spi.lang.GeneratedFile;
import java.util.List;

/**
 * The test strength hook of the validation loop (R11, LLD §10.5). Mutation testing (PIT) comes in
 * Phase 2; until then {@link #NONE} accepts every file.
 */
@FunctionalInterface
interface StrengthCheck {

  /** Accepts every file. */
  StrengthCheck NONE = (file, testIds) -> List.of();

  /**
   * Checks the strength of a validated file.
   *
   * @param file the file that compiled and passed
   * @param testIds the tests of the target clauses
   * @return the problems, sent back to the agent; empty if the tests are strong enough
   */
  List<String> check(GeneratedFile file, List<String> testIds);
}
