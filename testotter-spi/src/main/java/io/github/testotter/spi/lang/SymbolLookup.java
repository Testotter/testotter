package io.github.testotter.spi.lang;

/**
 * Answers whether the classes a spec refers to exist, for lint TOL005 and TOL006 (LLD §6). Provided
 * by the language adapter ({@link LanguageAdapter#symbols}).
 */
public interface SymbolLookup {

  /**
   * Returns whether a subject class exists.
   *
   * @param className fully qualified class name
   * @return true if the class exists in the main sources or on the compile class path
   */
  boolean classExists(String className);

  /**
   * Returns whether an {@code @TestotterDriver} with this name exists.
   *
   * @param name driver name
   * @return true if it exists
   */
  boolean driverExists(String name);

  /**
   * Returns whether an {@code @TestotterProbe} with this name exists.
   *
   * @param name probe name
   * @return true if it exists
   */
  boolean probeExists(String name);

  /**
   * Returns whether an {@code @TestotterFixtures} class with this name exists.
   *
   * @param name fixtures name
   * @return true if it exists
   */
  boolean fixturesExists(String name);
}
