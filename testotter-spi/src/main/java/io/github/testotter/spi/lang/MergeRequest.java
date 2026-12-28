package io.github.testotter.spi.lang;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * What to merge into a managed test class (LLD §10.6; generation only).
 *
 * @param file the managed file, for messages
 * @param existing the current source of the managed class, empty if it does not exist yet
 * @param generated the class the agent wrote, empty when only the deterministic edits apply
 * @param targets the clauses whose methods are taken from {@code generated}
 * @param removals the clauses whose methods are deleted
 * @param pending the targets that get {@code @TestotterPending}, with the spec's marker
 * @param resolved the clauses whose {@code @TestotterPending} is removed
 */
public record MergeRequest(
    Path file,
    Optional<String> existing,
    Optional<String> generated,
    List<ClauseId> targets,
    List<ClauseId> removals,
    Map<ClauseId, Pending> pending,
    List<ClauseId> resolved) {

  /** Rejects missing components and copies the collections. */
  public MergeRequest {
    Objects.requireNonNull(file, "file");
    Objects.requireNonNull(existing, "existing");
    Objects.requireNonNull(generated, "generated");
    targets = List.copyOf(targets);
    removals = List.copyOf(removals);
    pending = Map.copyOf(pending);
    resolved = List.copyOf(resolved);
  }
}
