package io.github.testotter.core.project;

import io.github.testotter.core.lock.Baseline;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.SpecDiscovery;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.core.verify.VerifyInput;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestDiscovery;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * The project as the deterministic operations see it (LLD §25.2), loaded once per operation.
 *
 * @param parsed the parsed specs, by path
 * @param discovery the discovered tests
 * @param testHashes the test hash of every managed test, by ID
 * @param fixtureHashes the fixture hash of every managed test file
 * @param locks the lock files, by spec path
 * @param specs the current hashes of every spec that parses
 * @param inputs the current hashes of every clause, by spec path and clause
 * @param invalidSpecs the specs that do not parse, by path
 * @param steering the rule sets of every steering layer
 */
public record ProjectSnapshot(
    List<ParsedSpec> parsed,
    TestDiscovery discovery,
    Map<String, String> testHashes,
    Map<Path, String> fixtureHashes,
    Map<String, LockFile> locks,
    List<CurrentSpec> specs,
    Map<String, Map<ClauseId, ClauseInputs>> inputs,
    List<String> invalidSpecs,
    LoadedSteering steering) {

  /** Copies the collections. */
  public ProjectSnapshot {
    parsed = List.copyOf(parsed);
    testHashes = Map.copyOf(testHashes);
    fixtureHashes = Map.copyOf(fixtureHashes);
    locks = Map.copyOf(locks);
    specs = List.copyOf(specs);
    inputs = Map.copyOf(inputs);
    invalidSpecs = List.copyOf(invalidSpecs);
    Objects.requireNonNull(steering, "steering");
  }

  /** Project files cannot be read (LLD §17). */
  public static final String IO = "TOE-703";

  /** Loads the project. */
  public static ProjectSnapshot load(final ProjectInputs project) {
    return new SnapshotLoader(project).load();
  }

  /** Parses the specs under the roots, by path. */
  public static List<ParsedSpec> parseSpecs(final Path projectDir, final List<String> specRoots) {
    final List<String> globs = specRoots.stream().map(root -> root + "/**/*.md").toList();
    try {
      return SpecDiscovery.find(projectDir, globs).stream().map(SpecParser::parse).toList();
    } catch (IOException e) {
      throw new TestotterException(
          IO,
          "cannot read the specs: " + e.getMessage(),
          "check that the project files can be read",
          e);
    }
  }

  /** Loads the steering of the project (LLD §7.2). */
  public static LoadedSteering loadSteering(
      final Path projectDir, final List<SteeringSource> sources) {
    return LoadedSteering.load(sources, new SteeringSourceContext(projectDir));
  }

  /**
   * The verifier input of this snapshot (LLD §12.1).
   *
   * @param projectDir the project directory
   * @param baseline the baseline, if any
   * @param exclude {@code verify.orphans.exclude}
   * @param pendingEnabled {@code verify.pending.enabled}
   * @return the input
   */
  public VerifyInput verifyInput(
      final Path projectDir,
      final Optional<Baseline> baseline,
      final List<String> exclude,
      final boolean pendingEnabled) {
    return new VerifyInput(
        projectDir,
        specs,
        locks,
        baseline,
        discovery.tests(),
        testHashes,
        fixtureHashes,
        exclude,
        pendingEnabled);
  }

  /** The current hashes of a clause, if its spec parses. */
  public Optional<ClauseInputs> clauseInputs(final String spec, final ClauseId clause) {
    return Optional.ofNullable(inputs.getOrDefault(spec, Map.of()).get(clause));
  }

  /** The discovered test with an ID. */
  public Optional<DiscoveredTest> test(final String id) {
    return discovery.tests().stream().filter(test -> test.id().equals(id)).findFirst();
  }

  /**
   * What a snapshot is loaded from.
   *
   * @param layout the project layout
   * @param specRoots the spec roots, relative to the project
   * @param steeringSources the steering sources
   * @param adapter the language adapter
   * @param pendingEnabled {@code verify.pending.enabled}
   */
  public record ProjectInputs(
      ProjectLayout layout,
      List<String> specRoots,
      List<SteeringSource> steeringSources,
      LanguageAdapter adapter,
      boolean pendingEnabled) {}
}
