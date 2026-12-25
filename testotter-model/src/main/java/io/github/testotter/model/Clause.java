package io.github.testotter.model;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

/**
 * One specified behaviour with a stable ID; maps to exactly one test method (LLD §4, §5.3).
 *
 * @param id the stable clause ID
 * @param title the heading text after the ID
 * @param steps the steps in source order; a step's index is its position in this list
 * @param table the example table, if the clause is data-driven
 * @param implNotes the {@code > impl:} notes, in source order
 * @param renamedFrom the previous ID from a {@code renamed-from} marker
 * @param pending the clause pending marker; overrides the spec-level value (LLD §5.5)
 * @param range the heading line to the last line of the clause
 * @param lineRoles the role of each non-empty source line, iterated in line order
 */
public record Clause(
    ClauseId id,
    String title,
    List<Step> steps,
    Optional<ExampleTable> table,
    List<String> implNotes,
    Optional<ClauseId> renamedFrom,
    Optional<Pending> pending,
    SourceRange range,
    Map<Integer, LineRole> lineRoles) {

  /** Rejects missing components and copies the collections. */
  public Clause {
    Objects.requireNonNull(id, "id");
    Objects.requireNonNull(title, "title");
    steps = List.copyOf(steps);
    Objects.requireNonNull(table, "table");
    implNotes = List.copyOf(implNotes);
    Objects.requireNonNull(renamedFrom, "renamedFrom");
    Objects.requireNonNull(pending, "pending");
    Objects.requireNonNull(range, "range");
    lineRoles = Collections.unmodifiableSortedMap(new TreeMap<>(lineRoles));
  }
}
