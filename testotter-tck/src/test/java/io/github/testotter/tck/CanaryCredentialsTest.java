package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.SpiVersionRange;
import io.github.testotter.spi.credentials.Credential;
import org.junit.jupiter.api.Test;

class CanaryCredentialsTest {

  @Test
  void everyNameResolvesToTheHiddenCanary() {
    final CanaryCredentials canary = new CanaryCredentials("tck-secret");

    assertThat(canary.resolve("anthropic.apiKey"))
        .contains(new Credential("anthropic.apiKey", "tck-secret"));
    assertThat(canary.toString()).doesNotContain("tck-secret");
    assertThat(canary.id()).isEqualTo("testotter-tck-canary");
    assertThat(SpiVersionRange.parse(canary.spiRange()).contains("0.1")).isTrue();
  }
}
