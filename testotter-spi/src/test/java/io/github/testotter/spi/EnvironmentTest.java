package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.spi.generate.GenerationEnvironment;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.policy.EffectiveConfigView;
import io.github.testotter.spi.report.ReportKind;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** The generation environment, the audit record and the closed SPI enums. */
class EnvironmentTest {

  private static final Clock CLOCK = Clock.fixed(Instant.EPOCH, ZoneOffset.UTC);
  private static final ProjectLayout LAYOUT =
      new ProjectLayout(
          Path.of("."), List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
  private static final EffectiveConfigView CONFIG = new EffectiveConfigView(Map.of());

  private static <T> T unused(final Class<T> type) {
    return type.cast(
        Proxy.newProxyInstance(
            Thread.currentThread().getContextClassLoader(),
            new Class<?>[] {type},
            (proxy, method, args) -> {
              throw new UnsupportedOperationException(method.getName());
            }));
  }

  @Test
  void environmentCopiesItsExtensionLists() {
    final List<GuardrailRule> guardrails = new ArrayList<>();
    final GenerationEnvironment environment =
        new GenerationEnvironment(
            LAYOUT,
            CONFIG,
            unused(LanguageAdapter.class),
            List.of(),
            unused(CredentialProvider.class),
            List.of(),
            guardrails,
            List.of(),
            List.of(),
            List.of(),
            CLOCK);

    guardrails.add(unused(GuardrailRule.class));

    assertThat(environment.guardrails()).isEmpty();
    assertThat(environment.clock()).isSameAs(CLOCK);
  }

  @Test
  void environmentRejectsMissingClock() {
    assertThatNullPointerException()
        .isThrownBy(() ->
            new GenerationEnvironment(
                LAYOUT,
                CONFIG,
                unused(LanguageAdapter.class),
                List.of(),
                unused(CredentialProvider.class),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                null))
        .withMessage("clock");
  }

  @Test
  void auditRecordKeepsItsFields() {
    final AuditRecord record =
        new AuditRecord(
            Instant.EPOCH,
            "0.1.0",
            "generate",
            "ci",
            "payments",
            List.of("REFUND-003"),
            "anthropic",
            "model-1",
            List.of(),
            0,
            10,
            20,
            BigDecimal.ONE,
            "accepted",
            Optional.empty());

    assertThat(record.clauseIds()).containsExactly("REFUND-003");
  }

  @Test
  void closedEnumsHaveTheLldMembers() {
    assertThat(ContextPurpose.values())
        .containsExactly(
            ContextPurpose.SUBJECT, ContextPurpose.SUPPORT, ContextPurpose.MANAGED_TEST);
    assertThat(ReportKind.valueOf("COVERAGE")).isEqualTo(ReportKind.COVERAGE);
    assertThat(AgentKind.values()).contains(AgentKind.MODEL);
  }
}
