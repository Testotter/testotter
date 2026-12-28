package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.junit.jupiter.api.Assertions.assertTimeoutPreemptively;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Contract for an {@link AgentAdapterFactory} and the adapters it creates (LLD §14.2, §29): a fixed
 * request returns a response with usage; an unresponsive backend fails within the request timeout;
 * {@code close()} releases resources; credentials never appear in logs, messages or {@code
 * toString()}.
 *
 * <p>The implementing test points the adapter at a local backend through {@link #settings()} and,
 * if it can, at an unresponsive one through {@link #unresponsiveSettings()}. By default every
 * credential name resolves to a random canary secret ({@link #credentials()}).
 */
// The checks are public: they are API that extension projects inherit from another package. The
// method count is the contract: one hook per input and one method per check (LLD §29).
@SuppressWarnings({"PMD.JUnitJupiterTestShouldBePackagePrivate", "PMD.TooManyMethods"})
public abstract class AgentAdapterContract extends ExtensionContract<AgentAdapterFactory> {

  /** Timeout of the request against the unresponsive backend. */
  private static final Duration SHORT_TIMEOUT = Duration.ofSeconds(1);

  /** Time an adapter may take beyond the timeout to give up. */
  private static final Duration GRACE = Duration.ofSeconds(5);

  /** The secret every name resolves to with the default {@link #credentials()}. */
  private final String canary = "testotter-tck-canary-" + UUID.randomUUID();

  /** Creates the contract. */
  protected AgentAdapterContract() {
    super();
  }

  /**
   * Returns the agent adapter factory under test.
   *
   * @return the factory under test
   */
  @Override
  protected abstract AgentAdapterFactory extension();

  /**
   * Returns the adapter settings under which the fixed request succeeds, such as the URL of a local
   * stub server.
   *
   * @return the settings, by default empty
   */
  protected Map<String, String> settings() {
    return Map.of();
  }

  /**
   * Returns settings under which the backend never answers, to check the timeout.
   *
   * @return the settings, or empty (the default) if the adapter cannot be made to wait
   */
  protected Optional<Map<String, String>> unresponsiveSettings() {
    return Optional.empty();
  }

  /**
   * Returns the credentials given to the factory.
   *
   * @return by default a provider resolving every name to the canary secret
   */
  protected CredentialProvider credentials() {
    return new CanaryCredentials(canary);
  }

  /**
   * Returns the secrets that must never be logged or shown.
   *
   * @return by default the canary secret
   */
  protected List<String> secrets() {
    return List.of(canary);
  }

  /**
   * Returns the fixed request of the checks.
   *
   * @param dir a fresh working directory
   * @return by default a short request for clause {@code TCK-001}, attempt 1, with a 30 s timeout
   */
  protected AgentRequest request(final Path dir) {
    return new AgentRequest(
        "You write JUnit tests.",
        "Answer with the JSON object {\"status\":\"ok\"}.",
        dir,
        dir.resolve("TckTest.java"),
        256,
        Duration.ofSeconds(30),
        Map.of("clauseIds", "TCK-001", "attempt", "1"));
  }

  /**
   * Checks that a closed adapter released its resources, such as HTTP clients or processes.
   *
   * @param adapter an adapter after {@code close()}
   */
  protected void assertResourcesReleased(final AgentAdapter adapter) {
    // Adapters without observable resources need no check.
  }

  /**
   * The fixed request returns a response with usage and a model ID.
   *
   * @param workDir a fresh working directory
   * @throws AgentException if the request fails
   */
  @Test
  public void generateReturnsUsage(@TempDir final Path workDir) throws AgentException {
    try (AgentAdapter adapter = create(settings())) {
      final AgentResponse response = adapter.generate(request(workDir));

      assertThat(response.usage()).as("usage").isNotNull();
      assertThat(response.modelId()).as("modelId").isNotBlank();
    }
  }

  /**
   * Against an unresponsive backend, {@code generate} fails within the request timeout.
   *
   * @param workDir a fresh working directory
   */
  @Test
  public void generateHonoursTimeout(@TempDir final Path workDir) {
    for (final Map<String, String> unresponsive : unresponsiveSettings().stream().toList()) {
      try (AgentAdapter adapter = create(unresponsive)) {
        final Throwable failure =
            assertTimeoutPreemptively(
                SHORT_TIMEOUT.plus(GRACE),
                () -> catchThrowable(() -> adapter.generate(shortRequest(workDir))),
                "time to give up");

        assertThat(failure)
            .as("generate against an unresponsive backend")
            .isInstanceOf(AgentException.class);
      }
    }
  }

  /**
   * {@code close()} can be called twice, releases resources, and a closed adapter refuses requests.
   *
   * @param workDir a fresh working directory
   * @throws AgentException if the request before closing fails
   */
  @Test
  // usedAndClosed has closed the adapter already; the check closes it again on purpose.
  @SuppressWarnings("PMD.CloseResource")
  public void closeReleasesResources(@TempDir final Path workDir) throws AgentException {
    final AgentAdapter adapter = usedAndClosed(workDir);

    assertThatCode(adapter::close).as("second close").doesNotThrowAnyException();
    assertResourcesReleased(adapter);
    assertThat(catchThrowable(() -> adapter.generate(request(workDir))))
        .as("generate after close")
        .isInstanceOf(IllegalStateException.class);
  }

  /**
   * Credentials are not logged and not part of messages or {@code toString()}.
   *
   * @param workDir a fresh working directory
   * @throws AgentException if the fixed request fails
   */
  @Test
  public void credentialsAreNeverLogged(@TempDir final Path workDir) throws AgentException {
    final List<String> shown = new ArrayList<>();
    try (LogCapture logs = new LogCapture()) {
      try (AgentAdapter adapter = create(settings())) {
        final AgentResponse response = adapter.generate(request(workDir));
        shown.add(adapter.toString());
        shown.add(response.toString());
        shown.add(response.rawText());
      }
      for (final Map<String, String> unresponsive : unresponsiveSettings().stream().toList()) {
        try (AgentAdapter adapter = create(unresponsive)) {
          shown.add(
              LogCapture.describe(catchThrowable(() -> adapter.generate(shortRequest(workDir)))));
        }
      }
      shown.addAll(logs.logged());
    }

    for (final String secret : secrets()) {
      assertThat(shown)
          .as("logs, messages and toString()")
          .noneMatch(text -> text.contains(secret));
    }
  }

  private AgentAdapter create(final Map<String, String> adapterSettings) {
    final AgentAdapterFactory factory = extension();
    factory.init(new ExtensionContext(factory.id(), Map.of()));
    return factory.create(adapterSettings, credentials());
  }

  private AgentAdapter usedAndClosed(final Path workDir) throws AgentException {
    try (AgentAdapter adapter = create(settings())) {
      adapter.generate(request(workDir));
      return adapter;
    }
  }

  private AgentRequest shortRequest(final Path workDir) {
    final AgentRequest request = request(workDir);
    return new AgentRequest(
        request.systemPrompt(),
        request.userPrompt(),
        request.workDir(),
        request.expectedOutputFile(),
        request.maxOutputTokens(),
        SHORT_TIMEOUT,
        request.metadata());
  }
}
