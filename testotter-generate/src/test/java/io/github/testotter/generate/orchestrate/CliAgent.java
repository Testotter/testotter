package io.github.testotter.generate.orchestrate;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A CLI agent ({@code cli}) that writes a good answer to its output file and records each request
 * and whether its work directory was empty.
 */
final class CliAgent implements AgentAdapterFactory {

  final List<AgentRequest> requests = new ArrayList<>();
  final List<Boolean> emptyWorkDirs = new ArrayList<>();

  @Override
  public String id() {
    return "cli";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public AgentAdapter create(
      final Map<String, String> settings, final CredentialProvider credentials) {
    return new Adapter();
  }

  /** The adapter, recording into the factory's lists. */
  private final class Adapter implements AgentAdapter {
    @Override
    public String id() {
      return "cli";
    }

    @Override
    public AgentKind kind() {
      return AgentKind.CLI_AGENT;
    }

    @Override
    public AgentResponse generate(final AgentRequest request) {
      requests.add(request);
      emptyWorkDirs.add(ProjectFiles.isEmpty(request.workDir()));
      try {
        Files.writeString(
            request.expectedOutputFile(), Answers.okAnswer(Answers.GOOD), StandardCharsets.UTF_8);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
      return new AgentResponse(
          "",
          Optional.of(request.expectedOutputFile()),
          new Usage(1, 1, BigDecimal.ONE),
          "cli-model");
    }

    @Override
    public void close() {
      // Nothing to release.
    }
  }
}
