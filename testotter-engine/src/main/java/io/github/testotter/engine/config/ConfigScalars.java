package io.github.testotter.engine.config;

import java.math.BigDecimal;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Parses and checks scalar values (LLD §26.3). A failure is an {@link IllegalArgumentException}
 * whose message says what was expected.
 */
final class ConfigScalars {

  private static final Pattern PACKAGE =
      Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*+(?:\\.[A-Za-z_$][A-Za-z0-9_$]*+)*+");

  private ConfigScalars() {}

  /** Parses a scalar from its text and checks its range. */
  static Object parse(final ConfigKey key, final String text) {
    final Object value;
    try {
      value =
          switch (key.type()) {
            case INTEGER -> Long.parseLong(text.strip());
            case DECIMAL -> new BigDecimal(text.strip());
            case RATIO -> Double.parseDouble(text.strip());
            case BOOLEAN -> bool(text);
            default -> text;
          };
    } catch (NumberFormatException e) {
      throw new IllegalArgumentException("expected " + describe(key), e);
    }
    check(key, value);
    return value;
  }

  private static Boolean bool(final String text) {
    final String lower = text.strip().toLowerCase(Locale.ROOT);
    if (!"true".equals(lower) && !"false".equals(lower)) {
      throw new NumberFormatException(text);
    }
    return Boolean.valueOf(lower);
  }

  private static void check(final ConfigKey key, final Object value) {
    final boolean valid =
        switch (key.type()) {
          case INTEGER -> (Long) value >= key.minimum();
          case DECIMAL -> ((BigDecimal) value).compareTo(BigDecimal.valueOf(key.minimum())) >= 0;
          case RATIO -> (Double) value >= 0.0 && (Double) value <= 1.0;
          case CHOICE -> key.choices().contains(value);
          case PACKAGE -> PACKAGE.matcher((String) value).matches();
          default -> true;
        };
    if (!valid) {
      throw new IllegalArgumentException("expected " + describe(key) + ", found " + value);
    }
  }

  /** What a key expects, for messages. */
  static String describe(final ConfigKey key) {
    return switch (key.type()) {
      case INTEGER -> "a whole number of at least " + key.minimum();
      case DECIMAL -> "a number of at least " + key.minimum();
      case RATIO -> "a number from 0 to 1";
      case BOOLEAN -> "true or false";
      case CHOICE -> "one of " + String.join(", ", key.choices());
      case PACKAGE -> "a package name, such as org.acme.integ";
      default -> "a value";
    };
  }
}
