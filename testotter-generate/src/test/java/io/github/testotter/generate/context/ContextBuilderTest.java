package io.github.testotter.generate.context;

import static io.github.testotter.generate.Fixtures.MANAGED_CLASS;
import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.steering.EffectiveSteering;
import io.github.testotter.generate.Fixtures;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The context builder admits and redacts the files of the refund fixture. */
class ContextBuilderTest extends ContextBuilderFixture {

  @Test
  void contextHoldsTheAdmittedFilesWithoutMethodBodies() throws IOException {
    final GenerationContext context = built(build(unit()));

    assertThat(context.files()).containsExactly(SUBJECT, SUPPORT, MANAGED_CLASS);
    assertThat(context.targets())
        .extracting(clause -> clause.id().value())
        .containsExactly("REFUND-001", "REFUND-002");
    assertThat(context.subject().canonicalText())
        .contains("public BigDecimal refund(BigDecimal amount, int ageDays);")
        .doesNotContain("ageDays <= windowDays");
    assertThat(context.support().canonicalText()).contains("public static BigDecimal amount(");
    assertThat(context.existingClassSource())
        .contains(Files.readString(dir.resolve(MANAGED_CLASS), StandardCharsets.UTF_8));
    assertThat(context.steering().renderedMarkdown()).isEqualTo("Use AssertJ.\n");
    assertThat(context.steering().hash()).isEqualTo("sha256:steering");
    assertThat(context.redactions()).isZero();
    assertThat(context.budget()).isEqualTo(BUDGET);
    assertThat(context.contentChars())
        .isEqualTo(
            "Use AssertJ.\n".length()
                + context.subject().canonicalText().length()
                + context.support().canonicalText().length()
                + context.existingClassSource().orElseThrow().length());
  }

  @Test
  void contextBodiesTrueSendsTheFullSubject() throws IOException {
    final Path spec = dir.resolve("specs/refund.md");
    Files.writeString(
        spec,
        Files.readString(spec, StandardCharsets.UTF_8)
            .replace(
                "subject: com.acme.RefundService\n",
                "subject: com.acme.RefundService\ncontextBodies: true\n"),
        StandardCharsets.UTF_8);

    final GenerationContext context = built(build(unit()));

    assertThat(context.subject().canonicalText()).contains("ageDays <= windowDays");
  }

  @Test
  void secretsAreRedactedInEveryText() throws IOException {
    final Path subject = dir.resolve(SUBJECT);
    Files.writeString(
        subject,
        Files.readString(subject, StandardCharsets.UTF_8)
            .replace("/** Refunds orders", "/** Key AKIAABCDEFGHIJKLMNOP. Refunds orders"),
        StandardCharsets.UTF_8);
    final Path managed = dir.resolve(MANAGED_CLASS);
    Files.writeString(
        managed,
        "// password: hunter2\r\n" + Files.readString(managed, StandardCharsets.UTF_8),
        StandardCharsets.UTF_8);
    final ContextPolicyChain chain =
        new ContextPolicyChain(
            new DefaultContextPolicy(List.of(), DefaultContextPolicy.DEFAULT_ALLOWLIST), List.of());

    final GenerationContext context =
        built(
            new ContextBuilder(new JavaLanguageAdapter(), layout, chain)
                .build(
                    unit(), new EffectiveSteering(List.of(), "token: abc\n", "sha256:s"), BUDGET));

    assertThat(context.subject().canonicalText())
        .contains("Key [REDACTED].")
        .doesNotContain("AKIA");
    assertThat(context.existingClassSource().orElseThrow())
        .startsWith("// password: [REDACTED]\n")
        .doesNotContain("\r");
    assertThat(context.steering().renderedMarkdown()).isEqualTo("token: [REDACTED]\n");
    assertThat(context.redactions()).isEqualTo(3);
  }

  @Test
  void aNewClassHasNoExistingSource() {
    final GenerationContext context = built(build(Fixtures.refundUnit(dir, Optional.empty())));

    assertThat(context.existingClassSource()).isEmpty();
    assertThat(context.files()).containsExactly(SUBJECT, SUPPORT);
  }

  @Test
  void aFileReadTwiceIsListedOnce() {
    final LanguageAdapter adapter = supportOnlyAdapter();
    final ContextPolicyChain chain =
        new ContextPolicyChain(
            new DefaultContextPolicy(List.of(), DefaultContextPolicy.DEFAULT_ALLOWLIST), List.of());

    final ContextResult result =
        new ContextBuilder(adapter, layout, chain)
            .build(Fixtures.refundUnit(dir, Optional.empty()), STEERING, BUDGET);

    assertThat(built(result).files()).containsExactly(SUPPORT);
  }
}
