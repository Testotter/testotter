package io.github.testotter.credentials.aws;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** A key source that answers fixed keys for every profile and records the requests. */
final class FixedKeys implements AwsKeySource {

  static final AwsKeys TEMPORARY =
      new AwsKeys("AKIATEST", "test-secret-key", Optional.of("test-session-token"));

  final List<Optional<String>> requests = new ArrayList<>();
  private final Optional<AwsKeys> keys;

  FixedKeys(final Optional<AwsKeys> keys) {
    this.keys = keys;
  }

  @Override
  public Optional<AwsKeys> load(final Optional<String> profile) {
    requests.add(profile);
    return keys;
  }
}
