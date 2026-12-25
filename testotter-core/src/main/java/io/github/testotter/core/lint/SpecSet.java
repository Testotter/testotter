package io.github.testotter.core.lint;

import io.github.testotter.core.spec.ParsedSpec;
import java.util.Comparator;
import java.util.List;

/**
 * The parsed specs of one module; clause IDs must be unique within it (TOL002).
 *
 * @param specs the specs, sorted by path
 */
public record SpecSet(List<ParsedSpec> specs) {

  /** Copies the specs and sorts them by path. */
  public SpecSet {
    specs = specs.stream().sorted(Comparator.comparing(ParsedSpec::path)).toList();
  }
}
