package io.github.testotter.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Records copy their collections: later changes to the inputs never leak in (LLD §4). */
class ImmutabilityTest {

  @Test
  void specCopiesItsLists() {
    final List<String> probes = new ArrayList<>(List.of("refund-events"));
    final List<String> steering = new ArrayList<>(List.of("assertj"));
    final List<String> tags = new ArrayList<>(List.of("payments"));
    final List<Clause> clauses = new ArrayList<>();
    final Spec spec = Fixtures.spec(probes, steering, tags, clauses);

    probes.add("other");
    steering.add("other");
    tags.add("other");
    clauses.add(Fixtures.clause(List.of(), List.of(), Map.of()));

    assertThat(spec.probes()).containsExactly("refund-events");
    assertThat(spec.steering()).containsExactly("assertj");
    assertThat(spec.tags()).containsExactly("payments");
    assertThat(spec.clauses()).isEmpty();
    assertThatThrownBy(() -> spec.tags().add("x"))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> spec.clauses().clear())
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void clauseCopiesItsCollections() {
    final List<Step> steps =
        new ArrayList<>(List.of(new Step(StepKind.GIVEN, "a payment captured 31 days ago", 26)));
    final List<String> notes = new ArrayList<>(List.of("use FixedClock"));
    final Map<Integer, LineRole> roles = new HashMap<>(Map.of(25, LineRole.HEADING));
    final Clause clause = Fixtures.clause(steps, notes, roles);

    steps.add(new Step(StepKind.THEN, "it is rejected", 28));
    notes.add("other");
    roles.put(26, LineRole.GIVEN);

    assertThat(clause.steps()).hasSize(1);
    assertThat(clause.implNotes()).containsExactly("use FixedClock");
    assertThat(clause.lineRoles()).containsOnlyKeys(25);
    assertThatThrownBy(() -> clause.steps().add(steps.get(0)))
        .isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> clause.lineRoles().put(27, LineRole.WHEN))
        .isInstanceOf(UnsupportedOperationException.class);
  }

  @Test
  void clauseIteratesLineRolesInLineOrder() {
    final Map<Integer, LineRole> roles = new HashMap<>();
    roles.put(30, LineRole.THEN);
    roles.put(25, LineRole.HEADING);
    roles.put(27, LineRole.WHEN);

    final Clause clause = Fixtures.clause(List.of(), List.of(), roles);

    assertThat(clause.lineRoles().keySet()).containsExactly(25, 27, 30);
  }

  @Test
  void exampleTableCopiesHeaderAndEveryRow() {
    final List<String> header = new ArrayList<>(List.of("amount", "result"));
    final List<String> row = new ArrayList<>(List.of("0", "INVALID_AMOUNT"));
    final List<List<String>> rows = new ArrayList<>(List.of(row));
    final ExampleTable table = new ExampleTable(header, rows, 33);

    header.add("other");
    row.set(0, "1");
    rows.add(List.of("-1", "INVALID_AMOUNT"));

    assertThat(table.header()).containsExactly("amount", "result");
    assertThat(table.rows()).containsExactly(List.of("0", "INVALID_AMOUNT"));
    assertThatThrownBy(() -> table.rows().get(0).set(0, "x"))
        .isInstanceOf(UnsupportedOperationException.class);
  }
}
