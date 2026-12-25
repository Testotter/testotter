package io.github.testotter.model;

import java.time.LocalDate;
import java.util.Objects;

/**
 * Pending marker of a clause or spec (LLD §5.5). An empty ticket is representable so that lint can
 * report it (TOL020).
 *
 * @param ticket ticket reference, free text
 * @param until last day (inclusive, UTC) on which the clause may stay pending
 */
public record Pending(String ticket, LocalDate until) {

  /** Rejects missing components. */
  public Pending {
    Objects.requireNonNull(ticket, "ticket");
    Objects.requireNonNull(until, "until");
  }
}
