package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.context.ContentKind;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.GenerationContextView;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import io.github.testotter.spi.generate.GenerateRequest;
import io.github.testotter.spi.generate.GenerateResult;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.spi.guardrail.SteeringLint;
import io.github.testotter.spi.policy.AgentCallView;
import io.github.testotter.spi.report.ReportDocument;
import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Context, guardrail, steering, report, audit and generate value types accept valid components. */
class OtherValuesTest {

  private static final Path FILE = Path.of("src/testotterTest/java/com/acme/RefundSpecTest.java");
  private static final ClauseId REFUND_003 = new ClauseId("REFUND-003");

  @Test
  void otherValuesAcceptValidComponents() {
    final Clause clause =
        new Clause(
            REFUND_003,
            "Refund rejected after 30 days",
            List.of(),
            Optional.empty(),
            List.of(),
            Optional.empty(),
            Optional.empty(),
            new SourceRange(1, 3),
            Map.of());
    final List<Object> values =
        List.of(
            new RuleSetDocument("testotter/steering/assertj.md", "---\nid: assertj\n---"),
            new SteeringSourceContext(Path.of(".")),
            new ContentOrigin(ContentKind.SOURCE_FILE, Optional.of(FILE)),
            new GenerationContextView("specs/refund.md", List.of(REFUND_003), List.of(FILE), 120),
            new GuardrailViolation("G004", "no Thread.sleep", Optional.of(12)),
            new GeneratedFileView(
                FILE, "class RefundSpecTest {}", FILE, Path.of("src/testotterTest/java")),
            new ClauseView(
                "specs/refund.md",
                Level.UNIT,
                clause,
                List.of(2),
                Set.of("com.acme.RefundService")),
            new EffectiveSteeringView(
                "# Steering",
                "sha256:3",
                List.of(new SteeringLint("assertj.no-hamcrest", "forbidImport", "org.hamcrest.*"))),
            new ReportDocument("{}"),
            new AgentCallView("generate", "anthropic", "model-1", Map.of(), List.of(), 120),
            new GenerateRequest(List.of(), List.of(REFUND_003), false, false, false, true, false),
            new GenerateResult(
                List.of(
                    new ClauseResult(
                        "specs/refund.md", REFUND_003, ClauseStatus.ACCEPTED, Optional.empty())),
                Usage.ZERO,
                new ReportDocument("{}")));

    assertThat(values).doesNotContainNull().hasSize(12);
  }
}
