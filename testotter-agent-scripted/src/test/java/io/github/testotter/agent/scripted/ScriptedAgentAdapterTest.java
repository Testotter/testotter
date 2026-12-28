package io.github.testotter.agent.scripted;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ScriptedAgentAdapterTest {

  @TempDir private Path workDir;

  private ScriptRunner scripts() {
    return new ScriptRunner(workDir);
  }

  @Test
  void replaysTheScriptOfTheSortedClausesAndTheAttempt() throws Exception {
    final Path dir = Files.createDirectories(workDir.resolve("scripts"));
    ScriptRunner.write(
        dir.resolve("REFUND-003+REFUND-004.2.json"),
        "{\"modelId\":\"canned\",\"usage\":{\"inputTokens\":100,\"outputTokens\":40,"
            + "\"costUsd\":0.25},\"response\":{ \"status\" : \"ok\", \"clauses\" : [] }}");

    final AgentResponse response =
        scripts().generate(Map.of("dir", dir.toString()), "REFUND-004, REFUND-003", "2");

    assertThat(response.rawText()).isEqualTo("{\"status\":\"ok\",\"clauses\":[]}");
    assertThat(response.usage()).isEqualTo(new Usage(100, 40, new BigDecimal("0.25")));
    assertThat(response.modelId()).isEqualTo("canned");
    assertThat(response.outputFile()).isEmpty();
  }

  @Test
  void aStringResponseIsReturnedVerbatimWithZeroUsageAndTheDefaultModel() throws Exception {
    ScriptRunner.write(
        scripts().scriptDir().resolve("REFUND-003.1.json"), "{\"response\":\"not json {\"}");

    final AgentResponse response = scripts().generate(Map.of(), "REFUND-003", "1");

    assertThat(response.rawText()).isEqualTo("not json {");
    assertThat(response.usage()).isEqualTo(Usage.ZERO);
    assertThat(response.modelId()).isEqualTo("scripted");
  }

  @Test
  void aRelativeDirIsResolvedAgainstTheWorkDirAndCostMayBeAString() throws Exception {
    ScriptRunner.write(
        Files.createDirectories(workDir.resolve("canned")).resolve("REFUND-003.3.json"),
        "{\"usage\":{\"costUsd\":\"1.50\"},\"response\":{}}");

    final AgentResponse response = scripts().generate(Map.of("dir", "canned"), "REFUND-003", "3");

    assertThat(response.usage()).isEqualTo(new Usage(0, 0, new BigDecimal("1.50")));
    assertThat(response.rawText()).isEqualTo("{}");
  }

  @Test
  void aMissingScriptNamesTheExpectedFile() {
    final String expected =
        workDir
            .resolve("src/test/resources/scripted/REFUND-003.2.json")
            .toAbsolutePath()
            .toString()
            .replace('\\', '/');

    assertThatThrownBy(() -> scripts().generate(Map.of(), "REFUND-003", "2"))
        .isInstanceOf(AgentException.class)
        .hasMessage("no scripted response: expected the file " + expected);
  }

  @Test
  void anUnreadableScriptIsReported() throws IOException {
    Files.createDirectories(scripts().scriptDir().resolve("REFUND-003.1.json"));

    assertThatThrownBy(() -> scripts().generate(Map.of(), "REFUND-003", "1"))
        .isInstanceOf(AgentException.class)
        .hasMessageStartingWith("cannot read the scripted response ")
        .hasMessageEndingWith("/src/test/resources/scripted/REFUND-003.1.json");
  }

  @Test
  void missingMetadataIsReported() {
    assertThatThrownBy(() -> scripts().generate(Map.of(), " ", "1"))
        .isInstanceOf(AgentException.class)
        .hasMessage("the scripted adapter needs metadata \"clauseIds\" to find the response");
    assertThatThrownBy(() -> scripts().generate(Map.of(), "REFUND-003", ""))
        .isInstanceOf(AgentException.class)
        .hasMessage("the scripted adapter needs metadata \"attempt\" to find the response");
  }

  @Test
  void theFactoryIsDiscoveredAndDescribesItsAdapter() {
    final AgentAdapterFactory factory =
        ServiceLoader.load(AgentAdapterFactory.class).stream()
            .map(ServiceLoader.Provider::get)
            .filter(found -> "scripted".equals(found.id()))
            .findFirst()
            .orElseThrow();

    try (AgentAdapter adapter =
        factory.create(Map.of("dir", "a\\b"), ScriptRunner.NO_CREDENTIALS)) {
      assertThat(adapter.id()).isEqualTo("scripted");
      assertThat(adapter.kind()).isEqualTo(AgentKind.MODEL);
      assertThat(adapter).hasToString("scripted agent adapter (a/b)");
    }
  }
}
