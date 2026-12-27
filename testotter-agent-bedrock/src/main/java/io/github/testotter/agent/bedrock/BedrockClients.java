package io.github.testotter.agent.bedrock;

import software.amazon.awssdk.auth.credentials.AwsCredentialsProvider;
import software.amazon.awssdk.awscore.retry.AwsRetryStrategy;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClientBuilder;

/** Creates Bedrock Runtime clients; tests replace it with a fake client. */
@FunctionalInterface
interface BedrockClients {

  /**
   * Creates a client.
   *
   * @param settings the adapter settings
   * @param credentials resolves the AWS keys for every call
   * @return a new client
   */
  BedrockRuntimeClient create(BedrockSettings settings, AwsCredentialsProvider credentials);

  /**
   * The real client: the settings' region and endpoint, and no SDK retries, so only the retries of
   * LLD §14.1 apply.
   *
   * @param settings the adapter settings
   * @param credentials resolves the AWS keys for every call
   * @return a new client
   */
  static BedrockRuntimeClient sdk(
      final BedrockSettings settings, final AwsCredentialsProvider credentials) {
    final BedrockRuntimeClientBuilder builder =
        BedrockRuntimeClient.builder()
            .region(Region.of(settings.region()))
            .credentialsProvider(credentials)
            .overrideConfiguration(config -> config.retryStrategy(AwsRetryStrategy.doNotRetry()));
    settings.endpoint().ifPresent(builder::endpointOverride);
    return builder.build();
  }
}
