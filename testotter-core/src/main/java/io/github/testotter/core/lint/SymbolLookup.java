package io.github.testotter.core.lint;

/** Answers whether the classes a spec refers to exist (TOL005, TOL006; language adapter, §9). */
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
}
