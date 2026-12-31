package io.github.testotter.core.lint;

import io.github.testotter.model.Spec;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.util.Optional;

/**
 * Answers whether the managed test class of a spec can be named (TOL015; the language adapter's
 * {@code planFile}, §9.1).
 */
@FunctionalInterface
public interface TestClassLookup {

  /**
   * Returns why no managed test class can be planned for a spec.
   *
   * @param spec a spec with valid front matter
   * @return the problem, or empty if the class can be planned
   */
  Optional<String> problem(Spec spec);

  /**
   * The lookup of a language adapter: the message of the error that {@code planFile} throws.
   *
   * @param adapter the language adapter
   * @param settings the spec roots and {@code generate.integrationPackage}
   * @return the lookup
   */
  static TestClassLookup planned(final LanguageAdapter adapter, final FilePlanSettings settings) {
    return spec -> {
      try {
        adapter.planFile(spec, settings);
        return Optional.empty();
      } catch (TestotterException e) {
        return Optional.of(e.getMessage());
      }
    };
  }
}
