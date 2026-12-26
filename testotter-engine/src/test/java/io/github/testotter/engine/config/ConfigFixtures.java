package io.github.testotter.engine.config;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/** Reads test resources. */
final class ConfigFixtures {

  /** The full LLD §26.1 example. */
  static final String FULL = "config/full/testotter.yaml";

  private ConfigFixtures() {}

  static String resource(final String name) {
    try (InputStream in = ConfigFixtures.class.getResourceAsStream("/" + name)) {
      if (in == null) {
        throw new IllegalArgumentException("missing resource " + name);
      }
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  static TestotterConfig parse(final String yaml) {
    return ConfigLoader.parse(yaml, ConfigLoader.DEFAULT_FILE, ConfigOverrides.none("cli"));
  }
}
