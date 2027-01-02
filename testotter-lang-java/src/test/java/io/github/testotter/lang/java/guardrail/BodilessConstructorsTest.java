package io.github.testotter.lang.java.guardrail;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Empty bodies for the bodiless constructors of a canonical text (LLD §9.4, §23.10). */
class BodilessConstructorsTest {

  @ParameterizedTest
  @ValueSource(
      strings = {
        "public RefundPolicy(int windowDays)",
        "RefundPolicy(Clock clock, int windowDays) throws PolicyException",
        "    protected Refund_2()",
        "private   Refund (int a)",
        "public <T> RefundPolicy(T seed)",
        "<T extends Money>Refund(T seed)",
        "Refund(Map<String, List<Money>> m)throws A, B",
        "Refund(@Nullable Money m)",
        "public Point",
        "Point "
      })
  void constructorDeclarations(final String text) {
    assertThat(BodilessConstructors.isConstructor(text)).isTrue();
  }

  @ParameterizedTest
  @ValueSource(
      strings = {
        "",
        "   ",
        "public Money refundable(Payment payment)",
        "return Refund(x)",
        "public",
        "publicRefund(int a)",
        "public <T RefundPolicy(T seed)",
        "public <T>",
        "Refund = x",
        "Refund(int a",
        "Refund(int a) {",
        "Refund(int a); Other(",
        "Refund(int a) throws",
        "Refund(int a) throwsX",
        "Refund(int a) throwsXY",
        "Refund=x",
        "Rëfund(int a)",
        "Refund(int a) extra",
        "Éclair(int a)"
      })
  void otherText(final String text) {
    assertThat(BodilessConstructors.isConstructor(text)).isFalse();
  }

  @Test
  void onlyBodilessConstructorsGetABody() {
    final String text =
        "class Refund {\r\n"
            + "    public Refund(int a);  \r\n"
            + "    public int days();\r\n"
            + "    Refund(long b) throws E;\n"
            + "    int x = 1;\r"
            + "    public Refund;\n"
            + "}";

    assertThat(BodilessConstructors.withBodies(text))
        .isEqualTo(
            """
            class Refund {
                public Refund(int a) {}
                public int days();
                Refund(long b) throws E {}
                int x = 1;
                public Refund {}
            }
            """);
  }

  @Test
  void anEmptyTextStaysEmpty() {
    assertThat(BodilessConstructors.withBodies("")).isEmpty();
  }
}
