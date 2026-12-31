package io.github.testotter.core.spec;

import static io.github.testotter.core.spec.Results.errors;
import static io.github.testotter.core.spec.Results.parsed;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import io.github.testotter.core.spec.FrontMatterError.Kind;
import io.github.testotter.model.Level;
import io.github.testotter.model.Pending;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/** Typed front matter values, required keys and type errors. */
class FrontMatterValuesTest {

  @Test
  void parsesEveryKeyIntoTypedValues() {
    final FrontMatter frontMatter =
        parsed(
            """
            ---
            testotter: 1
            level: integration
            subject: com.acme.payment.RefundService
            driver: payments
            probes: [ledger, mail]
            fixtures: [orders]
            steering:
              - assertj
            tags: [refund, money]
            environment: staging
            testClass: com.acme.RefundSpecTest
            idPrefix: REFUND
            contextBodies: True
            pending: { ticket: PAY-12, until: 2027-01-31 }
            ---
            # Refunds
            """);

    assertThat(frontMatter)
        .isEqualTo(
            new FrontMatter(
                1,
                Level.INTEGRATION,
                Optional.of("com.acme.payment.RefundService"),
                Optional.of("payments"),
                List.of("ledger", "mail"),
                List.of("orders"),
                List.of("assertj"),
                List.of("refund", "money"),
                Optional.of("staging"),
                Optional.of("REFUND"),
                Optional.of("com.acme.RefundSpecTest"),
                true,
                Optional.of(new Pending("PAY-12", LocalDate.of(2027, 1, 31))),
                List.of(),
                frontMatter.keyLines()));
    assertThat(frontMatter.keyLines())
        .containsExactly(
            entry("testotter", 2),
            entry("level", 3),
            entry("subject", 4),
            entry("driver", 5),
            entry("probes", 6),
            entry("fixtures", 7),
            entry("steering", 8),
            entry("tags", 10),
            entry("environment", 11),
            entry("testClass", 12),
            entry("idPrefix", 13),
            entry("contextBodies", 14),
            entry("pending", 15));
  }

  private static java.util.Map.Entry<String, Integer> entry(final String key, final int line) {
    return java.util.Map.entry(key, line);
  }

  @Test
  void minimalUnitSpecUsesDefaults() {
    final FrontMatter frontMatter =
        parsed("---\ntestotter: 1\nlevel: unit\nsubject: com.acme.Foo\n---\n");

    assertThat(frontMatter.level()).isEqualTo(Level.UNIT);
    assertThat(frontMatter.driver()).isEmpty();
    assertThat(frontMatter.probes()).isEmpty();
    assertThat(frontMatter.fixtures()).isEmpty();
    assertThat(frontMatter.contextBodies()).isFalse();
    assertThat(frontMatter.pending()).isEmpty();
  }

  @Test
  void missingRequiredKeysAreTypedErrorsWithLines() {
    assertThat(errors("---\ntestotter: 1\ntags: []\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key, FrontMatterError::line)
        .containsExactly(tuple(Kind.MISSING_KEY, "level", 1));
    assertThat(errors("---\nlevel: unit\nsubject: A\ntestotter:\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key, FrontMatterError::line)
        .containsExactly(tuple(Kind.MISSING_KEY, "testotter", 4));
  }

  @Test
  void levelDecidesWhetherSubjectOrDriverIsRequired() {
    assertThat(errors("---\ntestotter: 1\ndriver: d\nlevel: unit\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key, FrontMatterError::line)
        .containsExactly(tuple(Kind.MISSING_KEY, "subject", 4));
    assertThat(errors("---\ntestotter: 1\nlevel: integration\nsubject: A\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key, FrontMatterError::line)
        .containsExactly(tuple(Kind.MISSING_KEY, "driver", 3));
  }

  @Test
  void aWrongTypeIsNotAlsoReportedAsMissing() {
    assertThat(errors("---\ntestotter: 1\nlevel: unit\nsubject: [A]\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key)
        .containsExactly(tuple(Kind.WRONG_TYPE, "subject"));
  }

  @Test
  void wrongTypesAreTypedErrorsInLineOrder() {
    assertThat(
            errors(
                """
                ---
                testotter: "1"
                level: [unit]
                subject: A
                probes: ledger
                tags: [a, [b]]
                steering: [a, ~]
                contextBodies: yes
                pending: PAY-1
                ---
                """))
        .extracting(FrontMatterError::kind, FrontMatterError::key, FrontMatterError::line)
        .containsExactly(
            tuple(Kind.WRONG_TYPE, "testotter", 2),
            tuple(Kind.WRONG_TYPE, "level", 3),
            tuple(Kind.WRONG_TYPE, "probes", 5),
            tuple(Kind.WRONG_TYPE, "tags", 6),
            tuple(Kind.WRONG_TYPE, "steering", 7),
            tuple(Kind.WRONG_TYPE, "contextBodies", 8),
            tuple(Kind.WRONG_TYPE, "pending", 9));
  }

  @ParameterizedTest
  @ValueSource(strings = {"0x1", "1.0", "12345678901", "[1]"})
  void formatVersionMustBeADecimalInteger(final String version) {
    assertThat(errors("---\ntestotter: " + version + "\nlevel: unit\nsubject: A\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key)
        .containsExactly(tuple(Kind.WRONG_TYPE, "testotter"));
  }

  @Test
  void invalidValuesAreTypedErrors() {
    assertThat(errors("---\ntestotter: 2\nlevel: system\n---\n"))
        .extracting(FrontMatterError::kind, FrontMatterError::key, FrontMatterError::message)
        .containsExactly(
            tuple(Kind.INVALID_VALUE, "testotter", "unsupported format version 2; supported: 1"),
            tuple(
                Kind.INVALID_VALUE,
                "level",
                "level must be 'unit' or 'integration', not 'system'"));
  }
}
