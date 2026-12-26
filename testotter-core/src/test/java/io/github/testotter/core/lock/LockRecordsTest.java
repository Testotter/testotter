package io.github.testotter.core.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.ClauseId;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Lock records are immutable and sorted (LLD §11.1). */
class LockRecordsTest {

  @Test
  void clausesAreSortedAndUnmodifiable() {
    final LockFile lock = LockFixture.lock();

    assertThat(lock.clauses().keySet())
        .extracting(ClauseId::value)
        .containsExactly("REFUND-003", "REFUND-010");
    assertThatThrownBy(() -> lock.clauses().clear())
        .isInstanceOf(UnsupportedOperationException.class);
    assertThat(new LockFile(lock.spec(), lock.testClass(), lock.fixtureHash(), lock.clauses()))
        .isEqualTo(lock);
  }

  @Test
  void rejectsNullClauseIdsAndEntries() {
    final Map<ClauseId, LockEntry> nullId = new HashMap<>();
    nullId.put(null, LockFixture.lock().clauses().values().iterator().next());
    final Map<ClauseId, LockEntry> nullEntry = new HashMap<>();
    nullEntry.put(new ClauseId("REFUND-001"), null);

    assertThatNullPointerException().isThrownBy(() -> LockFile.of("s", "c", "f", nullId));
    assertThatNullPointerException().isThrownBy(() -> LockFile.of("s", "c", "f", nullEntry));
  }

  @Test
  void manualEntriesAreRecognized() {
    assertThat(
            LockFixture.lock().clauses().values().stream()
                .map(entry -> entry.provenance().isManual()))
        .containsExactly(false, true);
  }

  @Test
  void verdictsAreWrittenInLowerCase() {
    assertThat(Review.Verdict.INCONSISTENT.json()).isEqualTo("inconsistent");
  }
}
