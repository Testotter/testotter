package io.github.testotter.gradle;

import io.github.testotter.engine.TestotterVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Objects;
import java.util.Properties;

/**
 * The versions the plugin adds to user projects: Testotter's own and the JUnit version it was built
 * with.
 *
 * @param testotter the Testotter version, for {@code testotter-junit}
 * @param junit the JUnit version, for the JUnit BOM
 */
record PluginVersions(String testotter, String junit) {

  /** Rejects missing versions. */
  PluginVersions {
    Objects.requireNonNull(testotter, "testotter");
    Objects.requireNonNull(junit, "junit");
  }

  /** The versions of this plugin build. */
  static PluginVersions load() {
    try (InputStream in = PluginVersions.class.getResourceAsStream("plugin.properties")) {
      final Properties properties = new Properties();
      properties.load(Objects.requireNonNull(in, "plugin.properties"));
      return new PluginVersions(TestotterVersion.current(), properties.getProperty("junit"));
    } catch (IOException e) {
      throw new UncheckedIOException("cannot read plugin.properties", e);
    }
  }
}
