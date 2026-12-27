package io.github.testotter.credentials.aws;

import io.github.testotter.spi.credentials.CredentialProvider;
import io.github.testotter.tck.CredentialProviderContract;
import java.util.Optional;

/** The {@code aws} provider, with fixed keys, passes {@link CredentialProviderContract}. */
class AwsCredentialProviderContractTest extends CredentialProviderContract {

  @Override
  protected CredentialProvider extension() {
    return new AwsCredentialProvider(new FixedKeys(Optional.of(FixedKeys.TEMPORARY)));
  }

  @Override
  protected Optional<String> knownName() {
    return Optional.of(AwsCredentialProvider.DEFAULT);
  }
}
