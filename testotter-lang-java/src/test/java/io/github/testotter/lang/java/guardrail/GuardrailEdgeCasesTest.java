package io.github.testotter.lang.java.guardrail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Edge cases of the built-in rules that the per-rule fixtures do not reach. */
class GuardrailEdgeCasesTest {

  private static List<String> messages(final String ruleId, final String source) {
    return Fixtures.check(ruleId, source).stream().map(GuardrailViolation::message).toList();
  }

  @Test
  void assumptionsAndSleepsOfOtherOwnersAreAllowed() {
    final String source =
        """
        package com.acme;

        class RefundServiceSpecTest {
            void test() {
                Rules.assumeValid();
                Clock.sleep(5);
                sleep(5);
                foo.bar.sleep(5);
            }

            void sleep(final int seconds) {}
        }
        """;

    assertThat(Fixtures.check("G002", source)).isEmpty();
    assertThat(Fixtures.check("G004", source)).isEmpty();
  }

  @Test
  void g005ReadsItsLimitFromTheSettings() {
    final GuardrailRule rule = Fixtures.rule("G005");
    rule.init(new ExtensionContext(rule.id(), Map.of("maxTimeoutSeconds", "1")));
    final String source =
        """
        package com.acme;

        import org.junit.jupiter.api.Timeout;

        class RefundServiceSpecTest {
            @Timeout(value = 1500, unit = java.util.concurrent.TimeUnit.MILLISECONDS)
            void millis() {}

            @Timeout(1)
            void second() {}
        }
        """;

    assertThat(
            rule.check(
                Fixtures.file(source), Fixtures.clauseView(Fixtures.THEN_STEPS), Fixtures.STEERING))
        .extracting(GuardrailViolation::message)
        .containsExactly("the timeout 1500 ms exceeds generate.maxTimeoutSeconds (1 s)");
  }

  @Test
  void g005RejectsInvalidSettings() {
    final GuardrailRule rule = Fixtures.rule("G005");

    assertThatThrownBy(
            () -> rule.init(new ExtensionContext(rule.id(), Map.of("maxTimeoutSeconds", "0"))))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("at least 1");
    assertThatThrownBy(
            () -> rule.init(new ExtensionContext(rule.id(), Map.of("maxTimeoutSeconds", "x"))))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void g005ReportsBoundsItCannotVerify() {
    final String source =
        """
        package com.acme;

        import static org.awaitility.Awaitility.await;

        import java.time.Duration;
        import java.time.temporal.ChronoUnit;
        import org.junit.jupiter.api.Timeout;

        class RefundServiceSpecTest {
            @Timeout
            @Timeout(threadMode = SEPARATE_THREAD)
            @Timeout(value = 5, unit = MY_UNIT, threadMode = SEPARATE_THREAD)
            void annotated() {}

            void calls(final long seconds) {
                await().atMost(Duration.ofSeconds(1, 2));
                await().atMost(Duration.of(5, ChronoUnit.FOREVER));
                await().atMost(Duration.of(seconds, ChronoUnit.SECONDS));
                await().atMost(Duration.ofSeconds(seconds));
                await().atMost(Duration.between(null, null));
                await().atMost(Duration.of(5));
                await().timeout(Duration.ofSeconds(40));
                await().atMost(seconds, java.util.concurrent.TimeUnit.SECONDS);
                Other.atMost(100);
                other.atMost(100);
                await().pollDelay(Duration.ofMinutes(5));
            }
        }
        """;

    assertThat(messages("G005", source))
        .containsExactly(
            "cannot verify the timeout of @Timeout; use a literal of at most 30 s",
            "cannot verify the timeout of atMost; use a literal of at most 30 s",
            "cannot verify the timeout of atMost; use a literal of at most 30 s",
            "cannot verify the timeout of atMost; use a literal of at most 30 s",
            "cannot verify the timeout of atMost; use a literal of at most 30 s",
            "cannot verify the timeout of atMost; use a literal of at most 30 s",
            "cannot verify the timeout of atMost; use a literal of at most 30 s",
            "the timeout 40 s exceeds generate.maxTimeoutSeconds (30 s)",
            "cannot verify the timeout of atMost; use a literal of at most 30 s");
  }

  @Test
  void g007ReportsAClauseMethodThatIsNotATest() {
    final String source =
        """
        package com.acme;

        @TestotterSpec(other = "specs/refund.md")
        @TestotterSpec
        class RefundServiceSpecTest {
            @TestotterClause("REFUND-001")
            void notATest() {}
        }
        """;

    assertThat(messages("G007", source))
        .containsExactly(
            "method notATest has @TestotterClause(\"REFUND-001\") but is not a test method; add @Test",
            "the test class needs @TestotterSpec(\"specs/refund.md\")");
  }

  @Test
  void g007NeedsAValueOnTheSpecAnnotation() {
    assertThat(messages("G007", "@TestotterSpec\nclass RefundServiceSpecTest {}\n"))
        .contains("the test class needs @TestotterSpec(\"specs/refund.md\")");
  }

  @Test
  void g007ReportsAMissingClauseMethodAndAnEmptyFile() {
    assertThat(messages("G007", ""))
        .containsExactly(
            "no method has @TestotterClause(\"REFUND-001\"); add one test",
            "the test class needs @TestotterSpec(\"specs/refund.md\")");
  }

  @Test
  void g007RequiresTheMethodNameOfTheClauseTitle() {
    final String source =
        """
        @TestotterSpec("specs/refund.md")
        class RefundServiceSpecTest {
          @Test @TestotterClause("REFUND-001") void refunds() {}
        }
        """;

    assertThat(messages("G007", source))
        .containsExactly(
            "the test method of REFUND-001 must be named refundWithin30Days, not refunds");
  }
}
