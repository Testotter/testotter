package io.github.testotter.core.pipeline;

import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.lock.BaselineStore;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.SpecDiscovery;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.core.verify.Verifier;
import io.github.testotter.core.verify.VerifyInput;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SupportIndex;
import io.github.testotter.spi.lang.TestDiscovery;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * The deterministic pipeline in process, as the engine will run it (LLD §25): spec discovery and
 * parsing, lint, steering resolution, test discovery with the real Java adapter, hashes and verify.
 */
final class Pipeline {

  private final Path dir;
  private final LanguageAdapter adapter = new JavaLanguageAdapter();
  private final ProjectLayout layout;
  private final LockStore locks;
  private final Optional<String> integrationPackage;

  /**
   * The outcome of one run.
   *
   * @param findings the lint findings
   * @param discovery the discovered tests and the problems in their Testotter annotations
   * @param result the verify result
   * @param currentLocks the lock files that would match the project as it is now
   */
  record Run(
      List<LintFinding> findings,
      TestDiscovery discovery,
      VerifyResult result,
      Map<String, LockFile> currentLocks) {}

  Pipeline(final Path dir) {
    this(dir, Optional.empty());
  }

  /** A pipeline whose lint plans integration classes in {@code integrationPackage}. */
  Pipeline(final Path dir, final Optional<String> integrationPackage) {
    this.dir = dir;
    this.layout =
        new ProjectLayout(
            dir,
            List.of(dir.resolve("src/main/java")),
            List.of(dir.resolve("src/testotterSupport/java")),
            List.of(
                dir.resolve("src/testotterTest/java"),
                dir.resolve("src/testotterIntegrationTest/java")),
            List.of(dir.resolve("src/test/java")),
            List.of(),
            List.of());
    this.locks = new LockStore(dir);
    this.integrationPackage = integrationPackage;
  }

  /** The layout of the project: unit and integration managed roots, as the engine builds it. */
  ProjectLayout layout() {
    return layout;
  }

  /** Lint alone, which also runs when a driver or probe is unknown (verify fails then). */
  List<LintFinding> lint() throws IOException {
    return PipelineSteps.lint(
        adapter, layout, integrationPackage, locks, PipelineSteps.repoSteering(dir), parse());
  }

  private List<ParsedSpec> parse() throws IOException {
    return SpecDiscovery.find(dir, SpecDiscovery.DEFAULT_GLOBS).stream()
        .map(SpecParser::parse)
        .toList();
  }

  Run run() throws IOException {
    final List<ParsedSpec> parsed = parse();
    final LoadedSteering steering = PipelineSteps.repoSteering(dir);
    final List<LintFinding> findings =
        PipelineSteps.lint(adapter, layout, integrationPackage, locks, steering, parsed);
    final TestDiscovery discovery = adapter.discoverTests(layout);
    final Map<String, String> testHashes = new HashMap<>();
    final Map<Path, String> fixtureHashes = new HashMap<>();
    for (final DiscoveredTest test : discovery.tests()) {
      if (test.managed()) {
        testHashes.put(test.id(), adapter.testHash(test));
        fixtureHashes.computeIfAbsent(test.file(), adapter::fixtureHash);
      }
    }
    final SupportIndex support = adapter.indexSupport(layout);
    final List<CurrentSpec> specs = new ArrayList<>();
    final Map<String, LockFile> lockFiles = new HashMap<>();
    final Map<String, LockFile> currentLocks = new HashMap<>();
    for (final ParsedSpec file : parsed) {
      final Optional<LockFile> lock = locks.read(file.path());
      lock.ifPresent(found -> lockFiles.put(file.path(), found));
      final CurrentSpec current = SpecHashes.of(file, lock, steering, adapter, layout, support);
      specs.add(current);
      lock.ifPresent(found ->
          currentLocks.put(
              file.path(),
              SpecHashes.currentLock(found, current, discovery, testHashes, fixtureHashes)));
    }
    final VerifyResult result =
        Verifier.verify(
            new VerifyInput(
                dir,
                specs,
                lockFiles,
                new BaselineStore(
                        dir.resolve(BaselineStore.DEFAULT_PATH), BaselineStore.DEFAULT_PATH)
                    .read(),
                discovery.tests(),
                testHashes,
                fixtureHashes,
                List.of(),
                false));
    return new Run(findings, discovery, result, currentLocks);
  }
}
