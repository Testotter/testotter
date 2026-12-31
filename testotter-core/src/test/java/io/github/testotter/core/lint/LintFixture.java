package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.SymbolLookup;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/** Builds parsed specs and stubbed lookups for rule tests. */
final class LintFixture {

  /** Front matter of a valid unit spec whose subject exists. */
  static final String UNIT =
      """
      ---
      testotter: 1
      level: unit
      subject: com.acme.Refunds
      ---
      """;

  /** A spec whose front matter and markers have errors that belong to other rules. */
  static final String NOISE =
      """
      ---
      testotter: 1
      level: unit
      subject: A
      tags: x
      ---
      ## REFUND-001 R
      Then a
      <!-- testotter:skip -->
      """;

  private LintFixture() {}

  static ParsedSpec spec(final String path, final String text) {
    final SpecFile file =
        new SpecFile(path, Path.of(path), text, FrontMatterParser.parse(text).orElseThrow());
    return SpecParser.parse(file);
  }

  static ParsedSpec spec(final String text) {
    return spec("specs/refund.md", text);
  }

  static List<LintFinding> lint(final LintRule rule, final Stubs stubs, final ParsedSpec... specs) {
    return rule.check(new SpecSet(Arrays.asList(specs)), stubs.context()).stream()
        .sorted(LintFinding.ORDER)
        .toList();
  }

  static List<LintFinding> lint(final LintRule rule, final ParsedSpec... specs) {
    return lint(rule, new Stubs(), specs);
  }

  /** Lookups backed by sets; by default the subject {@code com.acme.Refunds} exists. */
  // One method per lookup method and one builder per stubbed fact.
  @SuppressWarnings("PMD.TooManyMethods")
  static final class Stubs implements SymbolLookup, LockLookup {

    private final Set<String> classes = new HashSet<>(Set.of("com.acme.Refunds"));
    private final Set<String> drivers = new HashSet<>();
    private final Set<String> probes = new HashSet<>();
    private final Set<String> fixtures = new HashSet<>();
    private final Map<String, String> classProblems = new HashMap<>();
    private final Set<String> steering = new HashSet<>();
    private final Map<ClauseId, Set<ClauseId>> lock = new HashMap<>();

    Stubs driver(final String name) {
      drivers.add(name);
      return this;
    }

    Stubs probe(final String name) {
      probes.add(name);
      return this;
    }

    Stubs fixtures(final String name) {
      fixtures.add(name);
      return this;
    }

    /** The test class of the spec at {@code path} cannot be planned, for this reason. */
    Stubs classProblem(final String path, final String problem) {
      classProblems.put(path, problem);
      return this;
    }

    Stubs steering(final String id) {
      steering.add(id);
      return this;
    }

    Stubs lockEntry(final String key, final String... previousIds) {
      lock.put(
          new ClauseId(key),
          Arrays.stream(previousIds)
              .map(ClauseId::new)
              .collect(java.util.stream.Collectors.toSet()));
      return this;
    }

    LintContext context() {
      return new LintContext(
          this,
          this,
          steering::contains,
          spec ->
              Optional.ofNullable(classProblems.get(spec.path().toString().replace('\\', '/'))));
    }

    @Override
    public boolean classExists(final String className) {
      return classes.contains(className);
    }

    @Override
    public boolean driverExists(final String name) {
      return drivers.contains(name);
    }

    @Override
    public boolean probeExists(final String name) {
      return probes.contains(name);
    }

    @Override
    public boolean fixturesExists(final String name) {
      return fixtures.contains(name);
    }

    @Override
    public Set<ClauseId> keys(final String specPath) {
      return lock.keySet();
    }

    @Override
    public Set<ClauseId> previousIds(final String specPath, final ClauseId key) {
      return lock.getOrDefault(key, Set.of());
    }
  }
}
