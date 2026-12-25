package io.github.testotter.spi.context;

import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;

/**
 * Read-only view of an assembled generation context, for {@link ContextPolicy#review} (LLD §23.3).
 *
 * @param specPath the spec being generated
 * @param clauseIds the target clauses
 * @param files the files in the context, repository-relative
 * @param contentChars the total size of the context in characters
 */
public record GenerationContextView(
    String specPath, List<ClauseId> clauseIds, List<Path> files, long contentChars) {
  /** Rejects missing components and copies the collections. */
  public GenerationContextView {
    Objects.requireNonNull(specPath, "specPath");
    clauseIds = List.copyOf(clauseIds);
    files = List.copyOf(files);
  }
}
