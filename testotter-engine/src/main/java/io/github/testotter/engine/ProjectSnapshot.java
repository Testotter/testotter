package io.github.testotter.engine;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.SpecDiscovery;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.model.ClauseId;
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
 */
record ProjectSnapshot(
    List<ParsedSpec> parsed,
    TestDiscovery discovery,
    Map<String, String> testHashes,
    Map<Path, String> fixtureHashes,
    Map<String, LockFile> locks,
    List<CurrentSpec> specs,
    Map<String, Map<ClauseId, ClauseInputs>> inputs,
    List<String> invalidSpecs) {

  /** Copies the collections. */
  ProjectSnapshot {
    parsed = List.copyOf(parsed);
    testHashes = Map.copyOf(testHashes);
    fixtureHashes = Map.copyOf(fixtureHashes);
    locks = Map.copyOf(locks);
    specs = List.copyOf(specs);
    inputs = Map.copyOf(inputs);
    invalidSpecs = List.copyOf(invalidSpecs);
  }

  /** Loads the project. */
  static ProjectSnapshot load(final ProjectInputs project) {
    return new SnapshotLoader(project).load();
  }

  /** Parses the specs under the roots, by path. */
  static List<ParsedSpec> parseSpecs(final Path projectDir, final List<String> specRoots) {
    final List<String> globs = specRoots.stream().map(root -> root + "/**/*.md").toList();
    try {
      return SpecDiscovery.find(projectDir, globs).stream().map(SpecParser::parse).toList();
    } catch (IOException e) {
      throw EngineErrors.io("cannot read the specs: " + e.getMessage(), e);
    }
  }

  /** Loads the steering of the project (LLD §7.2). */
  static LoadedSteering loadSteering(final Path projectDir, final List<SteeringSource> sources) {
    return LoadedSteering.load(sources, new SteeringSourceContext(projectDir));
  }

  /** The current hashes of a clause, if its spec parses. */
  Optional<ClauseInputs> clauseInputs(final String spec, final ClauseId clause) {
    return Optional.ofNullable(inputs.getOrDefault(spec, Map.of()).get(clause));
  }

  /** The discovered test with an ID. */
  Optional<DiscoveredTest> test(final String id) {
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
  record ProjectInputs(
      ProjectLayout layout,
      List<String> specRoots,
      List<SteeringSource> steeringSources,
      LanguageAdapter adapter,
      boolean pendingEnabled) {}
}
