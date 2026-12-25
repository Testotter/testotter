package io.github.testotter.spi.policy;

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
}
