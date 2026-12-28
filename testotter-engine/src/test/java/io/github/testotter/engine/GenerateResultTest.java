package io.github.testotter.engine;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** When a generation run fails (plan T9.8, LLD §25.1). */
class GenerateResultTest {

  @ParameterizedTest
  @CsvSource(
      delimiter = '|',
      value = {
        "ACCEPTED          |                                         | false",
        "AMBIGUOUS         |                                         | true",
        "FAILED            | the test does not compile               | true",
        "BLOCKED_BY_POLICY | context policy blocked a file           | true",
        "SKIPPED           | budget: agent.budget.maxClauses 1 reached | true",
        "SKIPPED           | up to date                              | false",
        "SKIPPED           |                                         | false"
      })
  void aStrictRunFailsOnUndoneClauses(
      final ClauseStatus status, final String detail, final boolean failed) {
    final GenerateResult strict = result(status, detail, true);
    final GenerateResult lenient = result(status, detail, false);

    assertThat(strict.failed()).isEqualTo(failed);
    assertThat(lenient.failed()).isFalse();
    assertThat(strict.count(status)).isOne();
  }

  private static GenerateResult result(
      final ClauseStatus status, final String detail, final boolean strict) {
    return new GenerateResult(
        List.of(
            new ClauseResult(
                "specs/a.md", new ClauseId("REFUND-001"), status, Optional.ofNullable(detail))),
        Usage.ZERO,
        strict,
        "{}");
  }
}
