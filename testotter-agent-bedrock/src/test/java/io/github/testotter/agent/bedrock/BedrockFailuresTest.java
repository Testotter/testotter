package io.github.testotter.agent.bedrock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.TransportRetry;
import java.util.List;
import org.junit.jupiter.api.Test;
import software.amazon.awssdk.awscore.exception.AwsErrorDetails;
import software.amazon.awssdk.core.exception.SdkClientException;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;
import software.amazon.awssdk.services.bedrockruntime.model.ValidationException;

class BedrockFailuresTest {

  private final BedrockCalls calls = new BedrockCalls();

  @Test
  void otherServiceErrorsFailWithoutRetry() {
    calls.fake.then(
        ValidationException.builder()
            .statusCode(400)
            .awsErrorDetails(
                AwsErrorDetails.builder()
                    .errorCode("ValidationException")
                    .errorMessage("bad model")
                    .build())
            .build());

    assertThatThrownBy(() -> calls.generate(Keys.settings("m")))
        .isInstanceOf(AgentException.class)
        .hasMessage("Amazon Bedrock answered HTTP 400 ValidationException: bad model");
    assertThat(calls.fake.requests).hasSize(1);
  }

  @Test
  void aServiceErrorWithoutDetailsUsesItsMessage() {
    calls.fake.then(ValidationException.builder().statusCode(403).message("denied").build());

    assertThatThrownBy(() -> calls.generate(Keys.settings("m")))
        .hasMessageStartingWith("Amazon Bedrock answered HTTP 403 denied");
  }

  @Test
  void truncatedAndUnexpectedStopsFail() {
    calls
        .fake
        .then(FakeBedrock.answer(StopReason.MAX_TOKENS, 1, 1, "{"))
        .then(FakeBedrock.answer(StopReason.GUARDRAIL_INTERVENED, 1, 1, "no"));

    assertThatThrownBy(() -> calls.generate(Keys.settings("m")))
        .isInstanceOf(AgentException.class)
        .hasMessage("the answer was cut off at max_tokens");
    assertThatThrownBy(() -> calls.generate(Keys.settings("m")))
        .isInstanceOf(AgentException.class)
        .hasMessage("unexpected stop reason \"guardrail_intervened\"");
  }

  @Test
  void missingOrMalformedKeysFailWithoutShowingThem() {
    assertThatThrownBy(() -> calls.generate(Keys.settings("m", "credential", "aws.profile.x")))
        .isInstanceOf(AgentException.class)
        .hasMessage(
            "no credential aws.profile.x for the bedrock adapter: configure AWS credentials or a"
                + " credential provider");
    for (final String secret :
        List.of("not-json-secret", "{\"accessKeyId\":\"AKIA\"}", "[\"secret-in-array\"]")) {
      assertThatThrownBy(() -> calls.generate(Keys.settings("m"), Keys.fixed(secret)))
          .isInstanceOf(AgentException.class)
          .hasMessage(
              "credential aws.default is not AWS keys: expected {\"accessKeyId\","
                  + " \"secretAccessKey\", \"sessionToken\"}")
          .hasNoCause();
    }
    assertThat(calls.fake.requests).isEmpty();
  }

  @Test
  void keysThatDisappearFailTheSdkCall() {
    final BedrockAgentAdapterFactory factory =
        new BedrockAgentAdapterFactory(
            new TransportRetry(),
            (settings, credentials) -> {
              assertThatThrownBy(credentials::resolveCredentials)
                  .isInstanceOf(SdkClientException.class)
                  .hasMessageStartingWith("no credential aws.default");
              return calls.fake;
            });

    try (AgentAdapter adapter = factory.create(Keys.settings("m"), Keys.fixed(null))) {
      assertThat(adapter).hasToString("bedrock agent adapter (m, eu-west-1)");
    }
  }
}
