package io.github.testotter.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Records reject missing components and impossible positions. */
class ValidationTest {

  @Test
  void sourceRangeAcceptsSingleLine() {
    assertThat(new SourceRange(3, 3).endLine()).isEqualTo(3);
  }

  @Test
  void sourceRangeRejectsLineZero() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new SourceRange(0, 2))
        .withMessageContaining("startLine");
  }

  @Test
  void sourceRangeRejectsEndBeforeStart() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new SourceRange(5, 4))
        .withMessageContaining("before startLine");
  }

  @Test
  void stepRejectsLineZeroAndMissingParts() {
    assertThatIllegalArgumentException().isThrownBy(() -> new Step(StepKind.THEN, "x", 0));
    assertThatNullPointerException().isThrownBy(() -> new Step(null, "x", 1));
    assertThatNullPointerException().isThrownBy(() -> new Step(StepKind.THEN, null, 1));
  }

  @Test
  void exampleTableRejectsLineZero() {
    assertThatIllegalArgumentException()
        .isThrownBy(() -> new ExampleTable(List.of("a"), List.of(), 0));
  }

  @Test
  void pendingAllowsEmptyTicketForLintButRejectsNulls() {
    assertThat(new Pending("", LocalDate.of(2027, 1, 31)).ticket()).isEmpty();
    assertThatNullPointerException().isThrownBy(() -> new Pending(null, LocalDate.MAX));
    assertThatNullPointerException().isThrownBy(() -> new Pending("PAY-1", null));
  }

  @Test
  void clauseAndSpecRejectNullLists() {
    assertThatNullPointerException().isThrownBy(() -> Fixtures.clause(null, List.of(), Map.of()));
    assertThatNullPointerException()
        .isThrownBy(() -> Fixtures.spec(List.of(), List.of(), List.of(), null));
  }
}
