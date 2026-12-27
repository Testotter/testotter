package io.github.testotter.credentials.aws;

import java.util.Optional;

/** Loads AWS keys; the default implementation is the only class that uses the AWS SDK. */
@FunctionalInterface
interface AwsKeySource {

  /**
   * Loads the keys of the default credential chain or of a named profile.
   *
   * @param profile the profile name, or empty for the default chain
   * @return the keys, or empty if none can be found
   */
  Optional<AwsKeys> load(Optional<String> profile);
}
