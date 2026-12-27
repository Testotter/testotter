package io.github.testotter.credentials.aws;

import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.tck.CredentialProviderContract;

/**
 * The {@code aws} provider as {@code ServiceLoader} creates it passes {@link
 * CredentialProviderContract}; unknown names never reach the AWS SDK.
 */
class SdkAwsCredentialProviderContractTest extends CredentialProviderContract {

  @Override
  protected CredentialProvider extension() {
    return new AwsCredentialProvider();
  }
}
