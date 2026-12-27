package io.github.testotter.engine;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.Properties;

/** The version of this Testotter build and of its {@code testotter-spi}. */
public final class TestotterVersion {

  private static final String VERSION = load();

  private TestotterVersion() {}

  /**
   * Returns the Testotter version, such as {@code 0.1.0}.
   *
   * @return the version of the engine, which every Testotter module shares
   */
  public static String current() {
    return VERSION;
  }

  /**
   * Returns the {@code testotter-spi} version extensions are checked against (LLD §24).
   *
   * @return the major and minor version, such as {@code 0.1}
   */
  public static String spi() {
    return spi(VERSION);
  }

  /** The major and minor part of a version. */
  static String spi(final String version) {
    final String[] parts = version.split("[.-]", -1);
    return parts.length < 2 ? parts[0] : parts[0] + "." + parts[1];
  }

  private static String load() {
    try (InputStream in = TestotterVersion.class.getResourceAsStream("version.properties")) {
      if (in == null) {
        throw new IllegalStateException("version.properties is missing");
      }
      final Properties properties = new Properties();
      properties.load(in);
      return properties.getProperty("version");
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }
}
