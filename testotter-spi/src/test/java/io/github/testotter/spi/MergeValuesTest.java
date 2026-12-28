package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.MergeRequest;
import io.github.testotter.spi.lang.MergeResult;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The merge values of the language SPI (LLD §10.6). */
class MergeValuesTest {

  private static final ClauseId ID = new ClauseId("REFUND-001");
  private static final Path FILE = Path.of("src/testotterTest/java/com/acme/RefundSpecTest.java");

  @Test
  void mergeRequestsCopyTheirCollections() {
    final List<ClauseId> targets = new ArrayList<>(List.of(ID));
    final Map<ClauseId, Pending> pending =
        new HashMap<>(Map.of(ID, new Pending("PAY-1", LocalDate.parse("2027-01-31"))));
    final MergeRequest request =
        new MergeRequest(
            FILE, Optional.of("a"), Optional.empty(), targets, targets, pending, targets);
    targets.clear();
    pending.clear();

    assertThat(request.targets()).containsExactly(ID);
    assertThat(request.removals()).containsExactly(ID);
    assertThat(request.resolved()).containsExactly(ID);
    assertThat(request.pending()).containsOnlyKeys(ID);
    assertThatThrownBy(() ->
            new MergeRequest(
                null,
                Optional.empty(),
                Optional.empty(),
                List.of(),
                List.of(),
                Map.of(),
                List.of()))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void mergeResultsCopyTheirCollections() {
    final Map<ClauseId, String> tests = new HashMap<>(Map.of(ID, "com.acme.A#a"));
    final List<String> problems = new ArrayList<>(List.of("x"));
    final MergeResult result = new MergeResult(Optional.empty(), true, tests, problems);
    tests.clear();
    problems.clear();

    assertThat(result.tests()).containsEntry(ID, "com.acme.A#a");
    assertThat(result.problems()).containsExactly("x");
    assertThat(result.fixtureChanged()).isTrue();
    assertThatThrownBy(() -> new MergeResult(null, false, Map.of(), List.of()))
        .isInstanceOf(NullPointerException.class);
  }
}
