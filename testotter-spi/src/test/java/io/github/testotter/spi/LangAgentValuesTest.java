package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import io.github.testotter.spi.lang.PromptTemplate;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import io.github.testotter.spi.lang.TestOutcome;
import io.github.testotter.spi.lang.TestRunResult;
import io.github.testotter.spi.lang.TestStatus;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

/** Language-adapter and agent value types accept valid components. */
class LangAgentValuesTest {

  private static final Path FILE = Path.of("src/testotterTest/java/com/acme/RefundSpecTest.java");
  private static final Path MAIN_FILE = Path.of("src/main/java/com/acme/RefundService.java");
  private static final ClauseId REFUND_003 = new ClauseId("REFUND-003");

  @Test
  void langAndAgentValuesAcceptValidComponents() {
    final List<Object> values =
        List.of(
            new PromptTemplate("junit-unit@1", "# Role"),
            new SubjectModel("class RefundService;", "sha256:1", List.of(MAIN_FILE), List.of()),
            new SupportIndex("class Payments;", "sha256:2", List.of(), List.of()),
            new GeneratedFilePlan(FILE, "com.acme.RefundSpecTest"),
            new GeneratedFile(FILE, "class RefundSpecTest {}"),
            new TestRunResult(
                List.of(
                    new TestOutcome(
                        "com.acme.RefundSpecTest#a",
                        TestStatus.PASSED,
                        Duration.ofMillis(5),
                        Optional.empty(),
                        Optional.empty()))),
            new DiscoveredTest(
                "com.acme.RefundSpecTest#a",
                FILE,
                new SourceRange(5, 9),
                true,
                Optional.of(REFUND_003),
                Optional.of("specs/refund.md"),
                Optional.empty(),
                Optional.empty()),
            new AgentRequest(
                "system", "user", Path.of("work"), FILE, 4096, Duration.ofMinutes(2), Map.of()),
            new AgentResponse("{}", Optional.of(FILE), Usage.ZERO, "model-1"));

    assertThat(values).doesNotContainNull().hasSize(9);
  }

  @Test
  void filePlanSettingsCopyTheRootsAndRequireThePackage() {
    final List<String> roots = new ArrayList<>(List.of("specs"));
    final FilePlanSettings settings = new FilePlanSettings(roots, Optional.of("com.acme.integ"));

    roots.clear();

    assertThat(settings.specRoots()).containsExactly("specs");
    assertThat(settings.integrationPackage()).contains("com.acme.integ");
    assertThatNullPointerException()
        .isThrownBy(() -> new FilePlanSettings(List.of(), null))
        .withMessage("integrationPackage");
  }
}
