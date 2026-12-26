package io.github.testotter.core.coverage;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.model.Spec;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The inputs of {@link CoverageEngine#compute} (LLD §13).
 *
 * @param specs the parsed specs, for the line roles and step lines of each clause
 * @param verify the verifier result of the same specs
 * @param results the test results of this build
 * @param strongTests the tests whose strength is verified: in Phase 1 the integration tests that
 *     pass guardrails G006 and G009 on the current source; unit tests are never strong
 * @param locks the lock files by spec path, for {@code assertedThenSteps}
 * @param testFiles the repo-relative source file of each test, by test ID
 */
public record CoverageInput(
    List<Spec> specs,
    VerifyResult verify,
    TestResults results,
    Set<String> strongTests,
    Map<String, LockFile> locks,
    Map<String, String> testFiles) {

  /** Rejects missing components and copies the collections. */
  public CoverageInput {
    specs = List.copyOf(specs);
    Objects.requireNonNull(verify, "verify");
    Objects.requireNonNull(results, "results");
    strongTests = Set.copyOf(strongTests);
    locks = Map.copyOf(locks);
    testFiles = Map.copyOf(testFiles);
  }
}
