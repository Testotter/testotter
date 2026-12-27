package io.github.testotter.agent.anthropic;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * The price of a model in USD per million input and output tokens (LLD §14.1).
 *
 * @param inputPerMillion USD per million input tokens
 * @param outputPerMillion USD per million output tokens
 */
record Price(BigDecimal inputPerMillion, BigDecimal outputPerMillion) {

  /** Rejects missing and negative prices. */
  Price {
    Objects.requireNonNull(inputPerMillion, "inputPerMillion");
    Objects.requireNonNull(outputPerMillion, "outputPerMillion");
    if (inputPerMillion.signum() < 0 || outputPerMillion.signum() < 0) {
      throw new IllegalArgumentException("prices must not be negative");
    }
  }

  /**
   * Returns the cost of a call.
   *
   * @param inputTokens input tokens
   * @param outputTokens output tokens
   * @return the cost in USD
   */
  BigDecimal cost(final long inputTokens, final long outputTokens) {
    return inputPerMillion
        .multiply(BigDecimal.valueOf(inputTokens))
        .add(outputPerMillion.multiply(BigDecimal.valueOf(outputTokens)))
        .movePointLeft(6);
  }

  /**
   * Returns the price of a model from the built-in table {@code prices.properties}.
   *
   * @param model the model ID
   * @return the price, or empty if the table does not list the model
   */
  static Optional<Price> builtIn(final String model) {
    return Optional.ofNullable(Table.PRICES.get(model));
  }

  /** The built-in table, read once. */
  private static final class Table {

    static final Map<String, Price> PRICES = read("prices.properties");

    private static Map<String, Price> read(final String resource) {
      final Properties properties = new Properties();
      try (InputStream in = Price.class.getResourceAsStream(resource)) {
        properties.load(
            new InputStreamReader(Objects.requireNonNull(in, resource), StandardCharsets.UTF_8));
      } catch (final IOException e) {
        throw new UncheckedIOException(e);
      }
      final Map<String, Price> prices = new HashMap<>();
      for (final String model : properties.stringPropertyNames()) {
        final String[] parts = properties.getProperty(model).split(",", -1);
        prices.put(
            model, new Price(new BigDecimal(parts[0].strip()), new BigDecimal(parts[1].strip())));
      }
      return Map.copyOf(prices);
    }
  }
}
