package io.github.testotter.core.verify;

import io.github.testotter.core.lock.Baseline;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Everything the verifier compares (LLD §12.1). Hashes are computed by the caller, so the verifier
 * is a pure function of this input.
 *
 * @param projectDir the project directory; exclude globs match test files relative to it
 * @param specs the specs with their current hashes
 * @param locks the lock files by spec path
 * @param baseline the baseline of accepted hand-written tests, if any
 * @param tests the discovered managed and hand-written tests, in discovery order
 * @param testHashes the current test hash of every managed test, by test ID
 * @param fixtureHashes the current fixture hash of every managed test file
 * @param orphanExcludes globs of hand-written test files that are exempt ({@code orphans.exclude})
 * @param pendingEnabled whether {@code verify.pending.enabled} is set
 */
public record VerifyInput(
    Path projectDir,
    List<CurrentSpec> specs,
    Map<String, LockFile> locks,
    Optional<Baseline> baseline,
    List<DiscoveredTest> tests,
    Map<String, String> testHashes,
    Map<Path, String> fixtureHashes,
    List<String> orphanExcludes,
    boolean pendingEnabled) {
  /** Rejects missing components and copies the collections. */
  public VerifyInput {
    Objects.requireNonNull(projectDir, "projectDir");
    specs = List.copyOf(specs);
    locks = Map.copyOf(locks);
    Objects.requireNonNull(baseline, "baseline");
    tests = List.copyOf(tests);
    testHashes = Map.copyOf(testHashes);
    fixtureHashes = Map.copyOf(fixtureHashes);
    orphanExcludes = List.copyOf(orphanExcludes);
  }
}
