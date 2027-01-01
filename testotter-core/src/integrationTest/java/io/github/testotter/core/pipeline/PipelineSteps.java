package io.github.testotter.core.pipeline;

import io.github.testotter.core.lint.LintContext;
import io.github.testotter.core.lint.LintFinding;
import io.github.testotter.core.lint.Linter;
import io.github.testotter.core.lint.SpecSet;
import io.github.testotter.core.lint.TestClassLookup;
import io.github.testotter.core.lint.TestMethodLookup;
import io.github.testotter.core.lock.LockFileLookup;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.steering.DirectorySteeringSource;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

/** Steering loading and lint as the engine will run them (LLD §6, §7). */
final class PipelineSteps {

  private PipelineSteps() {}

  /** Loads the repo steering from {@code testotter/steering/} (LLD §7.2). */
  static LoadedSteering repoSteering(final Path dir) {
    return LoadedSteering.load(
        List.of(
            new DirectorySteeringSource(SteeringLayer.REPO, dir.resolve("testotter/steering"), 0)),
        new SteeringSourceContext(dir));
  }

  /**
   * Lints the specs with the adapter's symbols and class plans, the lock files and the steering.
   */
  static List<LintFinding> lint(
      final LanguageAdapter adapter,
      final ProjectLayout layout,
      final Optional<String> integrationPackage,
      final LockStore locks,
      final LoadedSteering steering,
      final List<ParsedSpec> specs) {
    return new Linter(
            new LintContext(
                adapter.symbols(layout),
                new LockFileLookup(locks),
                steering,
                TestClassLookup.planned(
                    adapter, new FilePlanSettings(List.of("specs"), integrationPackage)),
                TestMethodLookup.of(adapter)))
        .lint(new SpecSet(specs));
  }
}
