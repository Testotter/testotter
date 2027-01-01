package io.github.testotter.core.lint;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.util.Map;

/**
 * Answers the test method name of each clause of a spec (TOL016; the language adapter's {@code
 * testMethodNames}, LLD §9.1).
 */
@FunctionalInterface
public interface TestMethodLookup {

  /** A lookup without names, for adapters that let the agent choose them. */
  TestMethodLookup NONE = spec -> Map.of();

  /**
   * Returns the method names of a spec's clauses.
   *
   * @param spec a spec with valid front matter
   * @return the method name by clause ID; empty if the names are not derived
   */
  Map<ClauseId, String> names(Spec spec);

  /**
   * The lookup of a language adapter.
   *
   * @param adapter the language adapter
   * @return the lookup
   */
  static TestMethodLookup of(final LanguageAdapter adapter) {
    return adapter::testMethodNames;
  }
}
