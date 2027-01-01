package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.SourceRange;
import io.github.testotter.model.Spec;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Test method names from clause titles (plan T10.10, LLD §9.1). */
class MethodNamesTest {

  @ParameterizedTest(name = "{0} {1} -> {2}")
  @CsvSource(
      delimiter = '|',
      value = {
        "REFUND-001 | Full refund                         | fullRefund",
        "REFUND-001 | Full refund inside the window       | fullRefundInsideTheWindow",
        "REFUND-002 | full-refund, (partial) & done!      | fullRefundPartialDone",
        "PAYINT-001 | A captured payment publishes a PaymentCaptured event"
            + " | aCapturedPaymentPublishesAPaymentCapturedEvent",
        "API-001    | HTTP error returns 404              | httpErrorReturns404",
        "REFUND-003 | Rückerstattung über Grenze          | rückerstattungÜberGrenze",
        "REFUND-004 | 30 days after delivery              | refund30DaysAfterDelivery",
        "REFUND-005 | New                                 | refundNew",
        "REFUND-006 | true                                | refundTrue",
        "REFUND-007 | Yield                               | refundYield",
        "REFUND-008 | ???                                 | refund008",
        "IF-010     | 2 steps                             | if2Steps",
        "REFUND-009 | Var                                 | var",
      })
  void nameIsTheTitleInLowerCamelCase(final String id, final String title, final String name) {
    assertThat(MethodNames.name(new ClauseId(id), title)).isEqualTo(name);
  }

  private static Clause clause(final String id, final String title) {
    return new Clause(
        new ClauseId(id),
        title,
        List.of(),
        Optional.empty(),
        List.of(),
        Optional.empty(),
        Optional.empty(),
        new SourceRange(1, 2),
        Map.of());
  }

  @Test
  void theAdapterNamesEveryClauseOfASpecInOrder() {
    final Spec spec =
        new Spec(
            Path.of("specs/refund.md"),
            1,
            Level.UNIT,
            Optional.of("com.acme.Refunds"),
            Optional.empty(),
            List.of(),
            List.of(),
            List.of(),
            List.of(),
            Optional.empty(),
            Optional.empty(),
            Optional.empty(),
            false,
            Optional.empty(),
            List.of(clause("REFUND-002", "Partial refund"), clause("REFUND-001", "Full refund")));

    assertThat(new JavaLanguageAdapter().testMethodNames(spec))
        .containsExactly(
            Map.entry(new ClauseId("REFUND-002"), "partialRefund"),
            Map.entry(new ClauseId("REFUND-001"), "fullRefund"));
  }
}
