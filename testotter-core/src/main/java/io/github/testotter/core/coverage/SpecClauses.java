package io.github.testotter.core.coverage;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Finds the parsed clause of a verdict by spec path and clause ID. */
final class SpecClauses {

  private final Map<String, Clause> clauses = new HashMap<>();

  SpecClauses(final List<Spec> specs) {
    for (final Spec spec : specs) {
      final String path = spec.path().toString().replace('\\', '/');
      spec.clauses().forEach(clause -> clauses.put(key(path, clause.id()), clause));
    }
  }

  /**
   * Returns a clause.
   *
   * @throws IllegalArgumentException if the spec has no such clause
   */
  Clause get(final String spec, final ClauseId clause) {
    final Clause found = clauses.get(key(spec, clause));
    if (found == null) {
      throw new IllegalArgumentException("no clause " + clause.value() + " in spec " + spec);
    }
    return found;
  }

  private static String key(final String spec, final ClauseId clause) {
    return spec + "#" + clause.value();
  }
}
