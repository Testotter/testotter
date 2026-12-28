package io.github.testotter.agent.claudecode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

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
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.TimeUnit;

/** The working directory, record directory, environment and calls of the fake-CLI tests. */
final class Harness {

  static final String KEY = "sk-ant-canary-4711";

  final Path tmp;
  final Path workDir;
  final Path record;
  final Map<String, String> environment;

  Harness(final Path tmp) throws IOException {
    this.tmp = tmp;
    workDir = tmp.resolve("module");
    Files.createDirectories(workDir.resolve("src/main/java/com/acme"));
    Files.writeString(workDir.resolve("src/main/java/com/acme/Refund.java"), "class Refund {}");
    record = tmp.resolve("record");
    environment = new HashMap<>(System.getenv());
    environment.keySet().removeIf(k -> k.startsWith("AWS_") || "LANG".equalsIgnoreCase(k));
    setPath(tmp.resolve("empty-bin").toString());
    environment.put("SECRET_TOKEN", "do-not-pass");
    environment.put("AWS_REGION", "eu-west-1");
    environment.put("AWS_PROFILE", "dev");
  }

  Throwable failure(final String mode) throws IOException {
    final Map<String, String> settings = settings(mode);
    final Path fake =
        FakeCli.write(tmp.resolve("fake-" + mode + "-sub"), mode, record, "sub/Out.json");
    settings.put("command", fake.toString());
    final Throwable failure = catchThrowable(() -> generate(settings, request("sub/Out.json")));
    assertThat(failure).isInstanceOf(AgentException.class);
    return failure;
  }

  Map<String, String> settings(final String mode) {
    final Path fake;
    try {
      fake = FakeCli.write(tmp.resolve("fake-" + mode), mode, record, "Out.json");
    } catch (final IOException e) {
      throw new IllegalStateException(e);
    }
    final Map<String, String> settings = new HashMap<>();
    settings.put("model", "claude-opus-5-6");
    settings.put("command", fake.toString());
    return settings;
  }

  AgentRequest request(final String output) {
    return request("You write JUnit tests.", "Write the test.", output, Duration.ofSeconds(30));
  }

  AgentRequest request(
      final String system, final String user, final String output, final Duration timeout) {
    return new AgentRequest(
        system,
        user,
        workDir,
        workDir.resolve(output),
        4096,
        timeout,
        Map.of("clauseIds", "REFUND-003", "attempt", "1"));
  }

  AgentResponse generate(final Map<String, String> settings, final AgentRequest request)
      throws AgentException {
    try (AgentAdapter adapter = factory().create(settings, credentials())) {
      return adapter.generate(request);
    }
  }

  ClaudeCodeAgentAdapterFactory factory() {
    return new ClaudeCodeAgentAdapterFactory(environment, Platform.current());
  }

  CredentialProvider credentials() {
    return new CredentialProvider() {
      @Override
      public String id() {
        return "test-credentials";
      }

      @Override
      public String spiRange() {
        return "[0.1,1.0)";
      }

      @Override
      public Optional<Credential> resolve(final String name) {
        if ("empty.key".equals(name)) {
          return Optional.of(new Credential(name, ""));
        }
        return "anthropic.apiKey".equals(name)
            ? Optional.of(new Credential(name, KEY))
            : Optional.empty();
      }
    };
  }

  String recorded(final String name) throws IOException {
    return Files.readString(record.resolve(name), StandardCharsets.UTF_8);
  }

  void awaitRecord() throws InterruptedException {
    final long end = System.nanoTime() + Duration.ofSeconds(20).toNanos();
    while (!Files.exists(record.resolve("files.txt")) && System.nanoTime() < end) {
      TimeUnit.MILLISECONDS.sleep(50);
    }
    assertThat(record.resolve("files.txt")).exists();
  }

  void setPath(final String path) {
    environment.keySet().removeIf("PATH"::equalsIgnoreCase);
    environment.put("PATH", path);
  }
}
