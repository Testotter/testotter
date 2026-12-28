package io.github.testotter.agent.scripted;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import java.util.Optional;

/** Writes scripts into a work directory and runs requests against them. */
final class ScriptRunner {

  /** Resolves nothing; the scripted adapter needs no credentials. */
  static final CredentialProvider NO_CREDENTIALS =
      new CredentialProvider() {
        @Override
        public String id() {
          return "no-credentials";
        }

        @Override
        public String spiRange() {
          return "[0.1,1.0)";
        }

        @Override
        public Optional<Credential> resolve(final String name) {
          return Optional.empty();
        }
      };

  private final Path workDir;

  ScriptRunner(final Path workDir) {
    this.workDir = workDir;
  }

  /** The default script directory under the work directory, created. */
  Path scriptDir() throws IOException {
    return Files.createDirectories(workDir.resolve(ScriptedAgentAdapterFactory.DEFAULT_DIR));
  }

  /** Runs one request for the clauses and attempt with a new adapter. */
  AgentResponse generate(
      final Map<String, String> settings, final String clauseIds, final String attempt)
      throws AgentException {
    try (AgentAdapter adapter =
        new ScriptedAgentAdapterFactory().create(settings, NO_CREDENTIALS)) {
      return adapter.generate(
          new AgentRequest(
              "system",
              "user",
              workDir,
              workDir.resolve("Out.java"),
              1000,
              Duration.ofSeconds(5),
              Map.of("clauseIds", clauseIds, "attempt", attempt)));
    }
  }

  /** Writes a UTF-8 file. */
  static void write(final Path file, final String content) throws IOException {
    Files.writeString(file, content, StandardCharsets.UTF_8);
  }
}
