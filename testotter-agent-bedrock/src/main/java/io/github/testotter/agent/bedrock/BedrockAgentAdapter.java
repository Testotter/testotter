package io.github.testotter.agent.bedrock;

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
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import software.amazon.awssdk.auth.credentials.AwsCredentials;
import software.amazon.awssdk.awscore.exception.AwsServiceException;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.InferenceConfiguration;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;
import software.amazon.awssdk.services.bedrockruntime.model.SystemContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.TokenUsage;

/**
 * Calls {@code BedrockRuntimeClient.converse} once per request, with transport retries (LLD §14.1).
 * The AWS keys are resolved from the credential chain for every call.
 */
final class BedrockAgentAdapter implements AgentAdapter {

  private static final System.Logger LOG = System.getLogger(BedrockAgentAdapter.class.getName());

  private final BedrockSettings settings;
  private final CredentialProvider credentials;
  private final TransportRetry retry;
  private final BedrockRuntimeClient client;
  private boolean closed;

  BedrockAgentAdapter(
      final BedrockSettings settings,
      final CredentialProvider credentials,
      final TransportRetry retry,
      final BedrockClients clients) {
    this.settings = settings;
    this.credentials = credentials;
    this.retry = retry;
    this.client = clients.create(settings, this::currentKeys);
  }

  @Override
  public String id() {
    return BedrockAgentAdapterFactory.EXTENSION_ID;
  }

  @Override
  public AgentKind kind() {
    return AgentKind.MODEL;
  }

  @Override
  public AgentResponse generate(final AgentRequest request) throws AgentException {
    if (closed) {
      throw new IllegalStateException("the bedrock adapter is closed");
    }
    AwsKeys.of(credential());
    final ConverseResponse response =
        retry.call(request.timeout(), remaining -> converse(request, remaining));
    final TokenUsage usage = response.usage();
    final long input =
        count(usage.inputTokens())
            + count(usage.cacheReadInputTokens())
            + count(usage.cacheWriteInputTokens());
    final long output = count(usage.outputTokens());
    LOG.log(
        Level.DEBUG,
        "bedrock call to {0}: {1} input and {2} output tokens",
        settings.model(),
        input,
        output);
    return new AgentResponse(
        text(response),
        Optional.empty(),
        new Usage(input, output, settings.cost(input, output)),
        settings.model());
  }

  private ConverseResponse converse(final AgentRequest request, final Duration remaining)
      throws IOException, AgentException {
    final InferenceConfiguration.Builder inference =
        InferenceConfiguration.builder().maxTokens(request.maxOutputTokens());
    settings.temperature().ifPresent(inference::temperature);
    final ConverseRequest.Builder converse =
        ConverseRequest.builder()
            .modelId(settings.model())
            .messages(
                Message.builder()
                    .role(ConversationRole.USER)
                    .content(ContentBlock.fromText(request.userPrompt()))
                    .build())
            .inferenceConfig(inference.build())
            .overrideConfiguration(
                config -> config.apiCallTimeout(remaining).apiCallAttemptTimeout(remaining));
    if (!request.systemPrompt().isEmpty()) {
      converse.system(SystemContentBlock.fromText(request.systemPrompt()));
    }
    try {
      return client.converse(converse.build());
    } catch (final AwsServiceException e) {
      final String error =
          "HTTP "
              + e.statusCode()
              + " "
              + Optional.ofNullable(e.awsErrorDetails())
                  .map(details -> details.errorCode() + ": " + details.errorMessage())
                  .orElse(e.getMessage());
      if (TransportRetry.isRetryable(e.statusCode())) {
        final RetryableStatusException retryable =
            new RetryableStatusException(e.statusCode(), error);
        retryable.initCause(e);
        throw retryable;
      }
      throw new AgentException("Amazon Bedrock answered " + error, e);
    } catch (final SdkClientException e) {
      throw new IOException("Amazon Bedrock call failed: " + e.getMessage(), e);
    }
  }

  private static String text(final ConverseResponse response) throws AgentException {
    final StopReason stop = response.stopReason();
    if (stop == StopReason.MAX_TOKENS) {
      throw new AgentException("the answer was cut off at max_tokens", null);
    }
    if (stop != StopReason.END_TURN && stop != StopReason.STOP_SEQUENCE) {
      throw new AgentException(
          "unexpected stop reason \"" + response.stopReasonAsString() + "\"", null);
    }
    final List<String> texts = new ArrayList<>();
    for (final ContentBlock block : response.output().message().content()) {
      if (block.text() != null) {
        texts.add(block.text());
      }
    }
    return String.join("", texts);
  }

  private static long count(final Integer tokens) {
    return tokens == null ? 0 : tokens;
  }

  private Credential credential() throws AgentException {
    return credentials
        .resolve(settings.credential())
        .orElseThrow(() ->
            new AgentException(
                "no credential "
                    + settings.credential()
                    + " for the bedrock adapter: configure AWS credentials or a credential"
                    + " provider",
                null));
  }

  /** The AWS keys for one SDK call, resolved again so temporary credentials stay fresh. */
  private AwsCredentials currentKeys() {
    try {
      return AwsKeys.of(credential());
    } catch (final AgentException e) {
      throw SdkClientException.create(e.getMessage(), e);
    }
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
    return "bedrock agent adapter (" + settings.model() + ", " + settings.region() + ")";
  }
}
