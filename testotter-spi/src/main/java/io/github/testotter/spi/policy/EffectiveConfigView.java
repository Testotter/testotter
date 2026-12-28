package io.github.testotter.spi.policy;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Read-only view of the effective configuration (LLD §26), flattened to dotted keys such as {@code
 * agent.generate.adapter}; list values are comma-separated.
 *
 * @param values the configuration values by dotted key
 */
public record EffectiveConfigView(Map<String, String> values) {

  /** Copies the values. */
  public EffectiveConfigView {
    values = Map.copyOf(values);
  }

  /**
   * Returns one value.
   *
   * @param key the dotted key
   * @return the value, or empty if not set
   */
  public Optional<String> get(final String key) {
    return Optional.ofNullable(values.get(key));
  }

  /**
   * Returns a list value: the elements of a comma-separated value, where {@code \,} is a comma and
   * {@code \\} a backslash inside an element (LLD §26.3).
   *
   * @param key the dotted key of a list
   * @return the elements, empty if the key is not set or the value is empty
   */
  public List<String> list(final String key) {
    final String value = values.get(key);
    if (value == null || value.isEmpty()) {
      return List.of();
    }
    final List<String> elements = new ArrayList<>();
    final StringBuilder element = new StringBuilder();
    boolean escaped = false;
    for (int i = 0; i < value.length(); i++) {
      final char c = value.charAt(i);
      if (escaped) {
        element.append(c);
        escaped = false;
      } else if (c == '\\') {
        escaped = true;
      } else if (c == ',') {
        elements.add(element.toString());
        element.setLength(0);
      } else {
        element.append(c);
      }
    }
    elements.add(element.toString());
    return List.copyOf(elements);
  }
}
