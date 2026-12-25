package io.github.testotter.credentials.aws;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

/** Keeps the module's test task active until real tests replace it. */
class PlaceholderTest {

  @Test
  void moduleTestTaskRuns() {
    assertThat(getClass().getPackageName()).isEqualTo("io.github.testotter.credentials.aws");
  }
}
