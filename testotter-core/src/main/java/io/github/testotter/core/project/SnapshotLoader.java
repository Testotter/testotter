package io.github.testotter.core.project;

import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.LockStore;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.steering.LoadedSteering;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestDiscovery;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;

/** Loads a {@link ProjectSnapshot}: specs, steering, tests and their hashes, and lock files. */
final class SnapshotLoader {

  private final ProjectSnapshot.ProjectInputs project;

  SnapshotLoader(final ProjectSnapshot.ProjectInputs project) {
    this.project = project;
  }

  ProjectSnapshot load() {
    final ProjectLayout layout = project.layout();
    final LanguageAdapter adapter = project.adapter();
    final List<ParsedSpec> parsed =
        ProjectSnapshot.parseSpecs(layout.projectDir(), project.specRoots());
    final TestDiscovery discovery = adapter.discoverTests(layout);
    final Map<String, String> testHashes = new TreeMap<>();
    final Map<Path, String> fixtureHashes = new HashMap<>();
    for (final DiscoveredTest test : discovery.tests()) {
      if (test.managed()) {
        testHashes.put(test.id(), adapter.testHash(test));
        fixtureHashes.computeIfAbsent(test.file(), adapter::fixtureHash);
      }
    }
    final LoadedSteering steering =
        ProjectSnapshot.loadSteering(layout.projectDir(), project.steeringSources());
    final ClauseHasher hasher =
        new ClauseHasher(
            steering,
            adapter,
            layout,
            adapter.indexSupport(layout).hash(),
            project.pendingEnabled());
    final LockStore store = new LockStore(layout.projectDir());
    final Map<String, LockFile> locks = new TreeMap<>();
    final List<CurrentSpec> specs = new ArrayList<>();
    final Map<String, Map<ClauseId, ClauseInputs>> inputs = new TreeMap<>();
    final List<String> invalid = new ArrayList<>();
    for (final ParsedSpec file : parsed) {
      final Optional<LockFile> lock = store.read(file.path());
      lock.ifPresent(found -> locks.put(file.path(), found));
      final Optional<Spec> spec = file.spec();
      if (spec.isPresent()) {
        final Map<ClauseId, ClauseInputs> clauses = hasher.hash(file, spec.get());
        inputs.put(file.path(), clauses);
        specs.add(ClauseHasher.current(spec.get(), clauses, lock));
      } else {
        invalid.add(file.path());
      }
    }
    return new ProjectSnapshot(
        parsed, discovery, testHashes, fixtureHashes, locks, specs, inputs, invalid, steering);
  }
}
