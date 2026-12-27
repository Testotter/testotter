package io.github.testotter.agent.bedrock;

import java.time.Duration;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import software.amazon.awssdk.awscore.AwsRequestOverrideConfiguration;
import software.amazon.awssdk.core.exception.ApiCallTimeoutException;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseOutput;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;
import software.amazon.awssdk.services.bedrockruntime.model.TokenUsage;

/**
 * A fake Bedrock Runtime client: {@code converse} answers the queued outcomes in turn, then {@link
 * #ok()}; the model ID {@code hang} waits for the call timeout and fails as the SDK does.
 */
final class FakeBedrock implements BedrockRuntimeClient {

  final List<ConverseRequest> requests = new ArrayList<>();
  private final Deque<Object> outcomes = new ArrayDeque<>();
  private boolean closed;
  private Runnable onCall = () -> {};

  /** A short successful answer. */
  static ConverseResponse ok() {
    return answer(StopReason.END_TURN, 1000, 500, "{\"status\":\"ok\"}");
  }

  static ConverseResponse answer(
      final StopReason stop, final int input, final int output, final String... texts) {
    final List<ContentBlock> content = new ArrayList<>();
    for (final String text : texts) {
      content.add(ContentBlock.fromText(text));
    }
    return ConverseResponse.builder()
        .stopReason(stop)
        .output(
            ConverseOutput.fromMessage(
                Message.builder().role(ConversationRole.ASSISTANT).content(content).build()))
        .usage(TokenUsage.builder().inputTokens(input).outputTokens(output).build())
        .build();
  }

  /** Queues a response or an exception to throw. */
  FakeBedrock then(final Object outcome) {
    outcomes.add(outcome);
    return this;
  }

  /** Runs an action at every call, as the SDK resolves credentials for every call. */
  void onCall(final Runnable action) {
    onCall = action;
  }

  boolean closed() {
    return closed;
  }

  @Override
  public ConverseResponse converse(final ConverseRequest request) {
    onCall.run();
    requests.add(request);
    if ("hang".equals(request.modelId())) {
      final Duration timeout =
          request
              .overrideConfiguration()
              .flatMap(AwsRequestOverrideConfiguration::apiCallTimeout)
              .orElseThrow();
      sleep(timeout);
      throw ApiCallTimeoutException.create(timeout.toMillis());
    }
    final Object outcome = outcomes.isEmpty() ? ok() : outcomes.remove();
    if (outcome instanceof RuntimeException failure) {
      throw failure;
    }
    return (ConverseResponse) outcome;
  }

  // Simulates the SDK waiting for its call timeout on the calling thread.
  @SuppressWarnings("PMD.DoNotUseThreads")
  private static void sleep(final Duration timeout) {
    try {
      Thread.sleep(timeout);
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public String serviceName() {
    return SERVICE_NAME;
  }

  @Override
  public void close() {
    closed = true;
  }
}
