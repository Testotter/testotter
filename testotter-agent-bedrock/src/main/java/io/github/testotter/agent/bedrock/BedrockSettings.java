package io.github.testotter.agent.bedrock;

import io.github.testotter.model.TestotterException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Map;
import java.util.Optional;

/**
 * The settings of the {@code bedrock} adapter (LLD §14.1).
 *
 * @param model the Bedrock model or inference profile ID, required
 * @param region the AWS region, required
 * @param credential the credential name of the AWS keys
 * @param endpoint an endpoint override, such as a VPC endpoint
 * @param temperature the sampling temperature, sent only when set
 * @param inputUsdPerMTok USD per million input tokens, required
 * @param outputUsdPerMTok USD per million output tokens, required
 */
record BedrockSettings(
    String model,
    String region,
    String credential,
    Optional<URI> endpoint,
    Optional<Float> temperature,
    BigDecimal inputUsdPerMTok,
    BigDecimal outputUsdPerMTok) {

  static final String DEFAULT_CREDENTIAL = "aws.default";

  /**
   * Reads and checks the settings.
   *
   * @param settings the adapter settings from {@code testotter.yaml}
   * @return the settings
   * @throws TestotterException {@code TOE-801} for a missing or invalid setting, {@code TOE-802}
   *     without prices
   */
  static BedrockSettings parse(final Map<String, String> settings) {
    final String model = required(settings, "model", "e.g. global.anthropic.claude-opus-5-6");
    final String region = required(settings, "region", "e.g. eu-west-1");
    final String input = settings.get("inputUsdPerMTok");
    final String output = settings.get("outputUsdPerMTok");
    if (input == null && output == null) {
      throw new TestotterException(
          "TOE-802",
          "the bedrock adapter has no price for model " + model,
          "set agent.generate.settings.inputUsdPerMTok and outputUsdPerMTok in testotter.yaml to"
              + " the on-demand USD prices per million input and output tokens of "
              + model
              + " in "
              + region
              + " (https://aws.amazon.com/bedrock/pricing/, or your negotiated AWS prices)");
    }
    if (input == null || output == null) {
      throw invalid("settings inputUsdPerMTok and outputUsdPerMTok must be set together", null);
    }
    final BigDecimal in = decimal("inputUsdPerMTok", input);
    final BigDecimal out = decimal("outputUsdPerMTok", output);
    if (in.signum() < 0 || out.signum() < 0) {
      throw invalid("settings inputUsdPerMTok and outputUsdPerMTok must not be negative", null);
    }
    return new BedrockSettings(
        model,
        region,
        settings.getOrDefault("credential", DEFAULT_CREDENTIAL),
        Optional.ofNullable(settings.get("endpoint")).map(BedrockSettings::endpoint),
        Optional.ofNullable(settings.get("temperature"))
            .map(value -> decimal("temperature", value).floatValue()),
        in,
        out);
  }

  /**
   * Returns the cost of a call.
   *
   * @param inputTokens input tokens
   * @param outputTokens output tokens
   * @return the cost in USD
   */
  BigDecimal cost(final long inputTokens, final long outputTokens) {
    return inputUsdPerMTok
        .multiply(BigDecimal.valueOf(inputTokens))
        .add(outputUsdPerMTok.multiply(BigDecimal.valueOf(outputTokens)))
        .movePointLeft(6);
  }

  private static String required(
      final Map<String, String> settings, final String name, final String example) {
    final String value = settings.getOrDefault(name, "").strip();
    if (value.isEmpty()) {
      throw invalid("needs the setting " + name + ", " + example, null);
    }
    return value;
  }

  private static URI endpoint(final String value) {
    try {
      final URI uri = new URI(value);
      final boolean web = "https".equals(uri.getScheme()) || "http".equals(uri.getScheme());
      if (web && uri.getHost() != null) {
        return uri;
      }
      throw invalid("setting endpoint must be an http or https URL, not " + value, null);
    } catch (final URISyntaxException e) {
      throw invalid("setting endpoint must be an http or https URL, not " + value, e);
    }
  }

  private static BigDecimal decimal(final String name, final String value) {
    try {
      return new BigDecimal(value.strip());
    } catch (final NumberFormatException e) {
      throw invalid("setting " + name + " must be a number, not " + value, e);
    }
  }

  private static TestotterException invalid(final String problem, final Throwable cause) {
    return new TestotterException(
        "TOE-801",
        "the bedrock adapter " + problem,
        "fix agent.generate.settings in testotter.yaml (LLD §14.1)",
        cause);
  }
}
