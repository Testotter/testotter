package io.github.testotter.lang.java.guardrail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** The types a canonical text refers to, resolved like G010 (LLD §10.4, §23.10). */
class ReferencedTypesTest {

  @Test
  void resolvesSignatureTypesThroughTheImportsAndThePackage() {
    final String text =
        """
        package com.acme;

        import com.acme.api.ApiResponse;
        import com.acme.model.*;
        import java.util.Map;
        import org.assertj.core.api.Assertions;

        @Audited
        public class RefundService<T> {
            public static final Money LIMIT = Money.of(Limits.MAX);

            public ApiResponse<Refund> refund(Map.Entry<String, T> order, Outer.Inner inner);

            public com.acme.internal.Db db();

            public RefundService self();

            @java.lang.Deprecated
            public Assertions assertions();
        }
        """;

    assertThat(ReferencedTypes.of(text))
        .containsExactly(
            "com.acme.Audited",
            "com.acme.Limits",
            "com.acme.Money",
            "com.acme.Outer",
            "com.acme.Refund",
            "com.acme.api.ApiResponse",
            "com.acme.internal.Db",
            "com.acme.model.Audited",
            "com.acme.model.Limits",
            "com.acme.model.Money",
            "com.acme.model.Outer",
            "com.acme.model.Refund");
  }

  @Test
  void constructorsWithoutABodyAsTheCanonicalTextPrintsThem() {
    final String text =
        """
        package com.acme.payments;

        public final class RefundPolicy {
            public RefundPolicy(int windowDays);

            RefundPolicy(Clock clock, int windowDays) throws PolicyException;

            public <T> RefundPolicy(T seed);

            public Money refundable(Payment payment, Money requested);
        }
        """;

    assertThat(ReferencedTypes.of(text))
        .containsExactly(
            "com.acme.payments.Clock",
            "com.acme.payments.Money",
            "com.acme.payments.Payment",
            "com.acme.payments.PolicyException");
  }

  @Test
  void aCompactConstructorWithoutABodyAsTheCanonicalTextPrintsIt() {
    final String text =
        """
        package com.acme.payments;

        public record Refund(Money amount, Payment payment) {
            public Refund;

            public static Refund of(Payment payment);
        }
        """;

    assertThat(ReferencedTypes.of(text))
        .containsExactly("com.acme.payments.Money", "com.acme.payments.Payment");
  }

  @Test
  void aTextThatDoesNotParseReferencesNothing() {
    assertThat(ReferencedTypes.of("class {")).isEmpty();
  }
}
