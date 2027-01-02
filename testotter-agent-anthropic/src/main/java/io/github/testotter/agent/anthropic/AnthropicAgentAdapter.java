package io.github.testotter.agent.anthropic;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.RetryableStatusException;
import io.github.testotter.spi.agent.TransportRetry;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.io.IOException;
import java.lang.System.Logger.Level;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Optional;

/**
 * Calls {@code POST /v1/messages} once per request, with transport retries (LLD §14.1). The API key
 * is resolved from the credential chain for every call and sent only in the {@code x-api-key}
 * header.
 */
final class AnthropicAgentAdapter implements AgentAdapter {

  private static final System.Logger LOG = System.getLogger(AnthropicAgentAdapter.class.getName());

  private final AnthropicSettings settings;
  private final CredentialProvider credentials;
  private final TransportRetry retry;
  private final HttpClient client;
  private final URI endpoint;
  private boolean closed;

  AnthropicAgentAdapter(
      final AnthropicSettings settings,
      final CredentialProvider credentials,
      final TransportRetry retry) {
    this.settings = settings;
    this.credentials = credentials;
    this.retry = retry;
    this.client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
    this.endpoint = URI.create(settings.baseUrl() + "/v1/messages");
  }

  @Override
  public String id() {
    return AnthropicAgentAdapterFactory.EXTENSION_ID;
  }

  @Override
  public AgentKind kind() {
    return AgentKind.MODEL;
  }

  @Override
  public AgentResponse generate(final AgentRequest request) throws AgentException {
    if (closed) {
      throw new IllegalStateException("the anthropic adapter is closed");
    }
    final Credential key =
        credentials
            .resolve(settings.credential())
            .orElseThrow(() ->
                new AgentException(
                    "no credential "
                        + settings.credential()
                        + " for the anthropic adapter: set ANTHROPIC_API_KEY or configure a"
                        + " credential provider",
                    null));
    final String body = MessagesApi.body(settings, request);
    final MessagesApi.Answer answer =
        retry.call(request.timeout(), remaining -> send(key, body, remaining));
    LOG.log(
        Level.DEBUG,
        "anthropic call to {0}: {1} input and {2} output tokens",
        answer.model(),
        answer.inputTokens(),
        answer.outputTokens());
    return new AgentResponse(
        JsonExtraction.firstObject(answer.text()),
        Optional.empty(),
        new Usage(
            answer.inputTokens(),
            answer.outputTokens(),
            settings.price().cost(answer.inputTokens(), answer.outputTokens())),
        answer.model());
  }

  // Keeps the interrupt flag when the HTTP call is interrupted.
  @SuppressWarnings("PMD.DoNotUseThreads")
  private MessagesApi.Answer send(final Credential key, final String body, final Duration remaining)
      throws IOException, AgentException {
    final HttpRequest http =
        HttpRequest.newBuilder(endpoint)
            .timeout(remaining)
            .header("content-type", "application/json")
            .header("anthropic-version", MessagesApi.VERSION)
            .header("x-api-key", key.secret())
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
    final HttpResponse<String> response;
    try {
      response = client.send(http, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new AgentException("the anthropic call was interrupted", e);
    }
    final int status = response.statusCode();
    if (status == 200) {
      return MessagesApi.answer(response.body(), settings.model());
    }
    final String error = MessagesApi.error(status, response.body());
    if (TransportRetry.isRetryable(status)) {
      throw new RetryableStatusException(status, error);
    }
    throw new AgentException("the Messages API answered " + error, null);
  }

  /**
   * Tells whether the HTTP client has stopped, for the contract test.
   *
   * @return whether the client is terminated
   */
  boolean released() {
    return client.isTerminated();
  }

  @Override
  public void close() {
    if (!closed) {
      closed = true;
      client.close();
    }
  }

  @Override
  public String toString() {
    return "anthropic agent adapter (" + settings.model() + ", " + settings.baseUrl() + ")";
  }
}
