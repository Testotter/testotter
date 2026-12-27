package io.github.testotter.engine;

import io.github.testotter.model.ClauseId;
import java.util.List;
import java.util.Objects;

/**
 * A clause whose inputs changed (state {@code INPUTS_CHANGED}).
 *
 * @param spec the spec path
 * @param clause the clause
 * @param causes the changed components, in {@link ImpactCause} order
 */
public record ImpactEntry(String spec, ClauseId clause, List<ImpactCause> causes) {

  /** Copies the list. */
  public ImpactEntry {
    Objects.requireNonNull(spec, "spec");
    Objects.requireNonNull(clause, "clause");
    causes = List.copyOf(causes);
  }
}
