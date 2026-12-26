package io.github.testotter.core.steering;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.steering.LintCheck.ForbidAnnotation;
import io.github.testotter.core.steering.LintCheck.ForbidCall;
import io.github.testotter.core.steering.LintCheck.ForbidImport;
import io.github.testotter.core.steering.LintCheck.MaxTimeoutSeconds;
import io.github.testotter.core.steering.LintCheck.RequireImport;
import io.github.testotter.model.Level;
import io.github.testotter.spi.steering.RuleSetDocument;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Steering file format (LLD §7.1, T2.1). */
class SteeringParserTest {

  static RuleSet parse(final String content) {
    return SteeringParser.parse(new RuleSetDocument("steering/x.md", content));
  }

  @Test
  void parsesTheAssertjExampleFromTheLld() throws IOException {
    final String content;
    try (InputStream in = getClass().getResourceAsStream("/golden/steering/assertj.md")) {
      content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }

    assertThat(SteeringParser.parse(new RuleSetDocument("testotter/steering/assertj.md", content)))
        .isEqualTo(
            new RuleSet(
                "assertj",
                "AssertJ assertions",
                List.of(Level.UNIT, Level.INTEGRATION),
                List.of(),
                false,
                List.of(
                    new SteeringRule(
                        "assertj.no-hamcrest", Optional.of(new ForbidImport("org.hamcrest.*"))),
                    new SteeringRule(
                        "assertj.no-junit-asserts",
                        Optional.of(new ForbidCall("org.junit.jupiter.api.Assertions.assert*")))),
                """
                Use AssertJ (`assertThat`) for all assertions. Prefer `assertThatThrownBy` for exceptions.
                Use `extracting` and `satisfies` instead of multiple getters ...\
                """,
                "testotter/steering/assertj.md"));
  }

  @Test
  void appliesDefaultsForOptionalKeys() {
    final RuleSet set = parse("---\nid: fixed-clock\n---\nUse FixedClock.\n");

    assertThat(set)
        .isEqualTo(
            new RuleSet(
                "fixed-clock",
                "fixed-clock",
                List.of(Level.UNIT, Level.INTEGRATION),
                List.of(),
                false,
                List.of(),
                "Use FixedClock.",
                "steering/x.md"));
    assertThat(set.appliesTo(Level.UNIT)).isTrue();
  }

  @Test
  void readsEveryKeyAndCheckType() {
    final RuleSet set =
        parse(
            """
            ---
            id: org.timing
            title: Timing
            appliesTo: [integration, integration]
            overrides: [assertj.no-hamcrest, junit.no-sleep]
            optional: true
            rules:
              - id: timing.awaitility
                lint: { requireImport: "org.awaitility.Awaitility" }
              - id: timing.no-timeout
                lint: { forbidAnnotation: "org.junit.jupiter.api.Timeout" }
              - id: timing.max
                lint: { maxTimeoutSeconds: 30 }
              - id: timing.prose-only
            ---
            Wait with Awaitility.
            """);

    assertThat(set.appliesTo()).containsExactly(Level.INTEGRATION);
    assertThat(set.appliesTo(Level.UNIT)).isFalse();
    assertThat(set.overrides()).containsExactly("assertj.no-hamcrest", "junit.no-sleep");
    assertThat(set.optional()).isTrue();
    assertThat(set.rules())
        .containsExactly(
            new SteeringRule(
                "timing.awaitility", Optional.of(new RequireImport("org.awaitility.Awaitility"))),
            new SteeringRule(
                "timing.no-timeout",
                Optional.of(new ForbidAnnotation("org.junit.jupiter.api.Timeout"))),
            new SteeringRule("timing.max", Optional.of(new MaxTimeoutSeconds(30))),
            new SteeringRule("timing.prose-only", Optional.empty()));
  }

  @Test
  void normalizesTheBody() {
    assertThat(
            parse("\uFEFF---\r\nid: a1\r\n---  \r\n\r\n  \r\n    indented\r\nnext\r\n\r\n").body())
        .isEqualTo("    indented\nnext");
    assertThat(parse("---\nid: a1\n---").body()).isEmpty();
  }

  @Test
  void optionalFalseIsAllowed() {
    assertThat(parse("---\nid: a1\noptional: false\n---\n").optional()).isFalse();
  }
}
