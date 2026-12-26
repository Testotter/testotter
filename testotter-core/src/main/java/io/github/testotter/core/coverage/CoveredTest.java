package io.github.testotter.core.coverage;

import java.util.Objects;
import java.util.Optional;

/**
 * A managed test of a clause in the coverage report (LLD §11.3).
 *
 * @param id the test ID, such as {@code com.acme.FooSpecTest#bar}
 * @param file the repo-relative source file with {@code /} separators, if known
 */
public record CoveredTest(String id, Optional<String> file) {

  /** Rejects missing components. */
  public CoveredTest {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(file, "file");
  }
}
