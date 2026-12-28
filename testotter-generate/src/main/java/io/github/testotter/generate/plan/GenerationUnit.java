package io.github.testotter.generate.plan;

import io.github.testotter.model.Spec;
import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The work on one spec and its test class (LLD §10.1).
 *
 * @param specPath the spec path, relative to the project with {@code /}
 * @param spec the parsed spec
 * @param targets the clauses to generate, by clause ID
 * @param removals the managed tests of removed clauses, deleted without an agent call, by clause ID
 *     then test ID
 * @param renames the clause renames, migrated without an agent call, by new clause ID
 * @param existingClass the file of the spec's managed test class, if it has one
 */
public record GenerationUnit(
    String specPath,
    Spec spec,
    List<PlannedClause> targets,
    List<PlannedRemoval> removals,
    List<PlannedRename> renames,
    Optional<Path> existingClass) {
  /** Rejects missing components and copies the collections. */
  public GenerationUnit {
    Objects.requireNonNull(specPath, "specPath");
    Objects.requireNonNull(spec, "spec");
    targets = List.copyOf(targets);
    removals = List.copyOf(removals);
    renames = List.copyOf(renames);
    Objects.requireNonNull(existingClass, "existingClass");
  }

  /**
   * Whether the unit needs an agent call: it has a clause to generate.
   *
   * @return true if {@link #targets()} is not empty
   */
  public boolean needsAgent() {
    return !targets.isEmpty();
  }
}
