package io.github.testotter.agent.anthropic;

import io.github.testotter.model.TestotterException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * The settings of the {@code anthropic} adapter (LLD §14.1).
 *
 * @param model the model ID, required
 * @param credential the credential name of the API key
 * @param baseUrl the API base URL
 * @param maxTokens an upper bound for {@code max_tokens}
 * @param effort the {@code output_config.effort}, sent only when set
 * @param temperature the sampling temperature, sent only when set
 * @param price the price of the model
 */
record AnthropicSettings(
    String model,
    String credential,
    URI baseUrl,
    OptionalInt maxTokens,
    Optional<String> effort,
    Optional<BigDecimal> temperature,
    Price price) {

  static final String DEFAULT_CREDENTIAL = "anthropic.apiKey";
  static final URI DEFAULT_BASE_URL = URI.create("https://api.anthropic.com");
  private static final Set<String> EFFORTS = Set.of("low", "medium", "high", "xhigh", "max");

  /**
   * Reads and checks the settings.
   *
   * @param settings the adapter settings from {@code testotter.yaml}
   * @return the settings
   * @throws TestotterException {@code TOE-801} for a missing or invalid setting, {@code TOE-802}
   *     for a model without a price
   */
  static AnthropicSettings parse(final Map<String, String> settings) {
    final String model = settings.getOrDefault("model", "").strip();
    if (model.isEmpty()) {
      throw invalid("needs the setting model, e.g. claude-opus-5-6");
    }
    final String effort = settings.getOrDefault("effort", "");
    if (!effort.isEmpty() && !EFFORTS.contains(effort)) {
      throw invalid("setting effort must be one of low, medium, high, xhigh, max, not " + effort);
    }
    return new AnthropicSettings(
        model,
        settings.getOrDefault("credential", DEFAULT_CREDENTIAL),
        baseUrl(settings.get("baseUrl")),
        maxTokens(settings.get("maxTokens")),
        effort.isEmpty() ? Optional.empty() : Optional.of(effort),
        Optional.ofNullable(settings.get("temperature")).map(t -> decimal("temperature", t)),
        price(model, settings));
  }

  private static URI baseUrl(final String value) {
    if (value == null) {
      return DEFAULT_BASE_URL;
    }
    try {
      final URI uri = new URI(value.endsWith("/") ? value.substring(0, value.length() - 1) : value);
      final boolean web = "https".equals(uri.getScheme()) || "http".equals(uri.getScheme());
      if (!web || uri.getHost() == null) {
        throw invalid("setting baseUrl must be an http or https URL, not " + value);
      }
      return uri;
    } catch (final URISyntaxException e) {
      throw invalid("setting baseUrl must be an http or https URL, not " + value, e);
    }
  }

  private static OptionalInt maxTokens(final String value) {
    if (value == null) {
      return OptionalInt.empty();
    }
    try {
      final int tokens = Integer.parseInt(value.strip());
      if (tokens > 0) {
        return OptionalInt.of(tokens);
      }
    } catch (final NumberFormatException e) {
      // Reported below.
    }
    throw invalid("setting maxTokens must be a positive whole number, not " + value);
  }

  private static Price price(final String model, final Map<String, String> settings) {
    final String input = settings.get("inputUsdPerMTok");
    final String output = settings.get("outputUsdPerMTok");
    if (input == null && output == null) {
      return Price.builtIn(model)
          .orElseThrow(() ->
              new TestotterException(
                  "TOE-802",
                  "the anthropic adapter has no price for model " + model,
                  "set agent.generate.settings.inputUsdPerMTok and outputUsdPerMTok in"
                      + " testotter.yaml"));
    }
    if (input == null || output == null) {
      throw invalid("settings inputUsdPerMTok and outputUsdPerMTok must be set together");
    }
    final BigDecimal in = decimal("inputUsdPerMTok", input);
    final BigDecimal out = decimal("outputUsdPerMTok", output);
    if (in.signum() < 0 || out.signum() < 0) {
      throw invalid("settings inputUsdPerMTok and outputUsdPerMTok must not be negative");
    }
    return new Price(in, out);
  }

  private static BigDecimal decimal(final String name, final String value) {
    try {
      return new BigDecimal(value.strip());
    } catch (final NumberFormatException e) {
      throw invalid("setting " + name + " must be a number, not " + value, e);
    }
  }

  private static TestotterException invalid(final String problem) {
    return invalid(problem, null);
  }

  private static TestotterException invalid(final String problem, final Throwable cause) {
    return new TestotterException(
        "TOE-801",
        "the anthropic adapter " + problem,
        "fix agent.generate.settings in testotter.yaml (LLD §14.1)",
        cause);
  }
}
