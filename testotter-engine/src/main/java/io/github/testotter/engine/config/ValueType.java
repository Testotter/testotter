package io.github.testotter.engine.config;

/** The type of a configuration value (LLD §26.1). */
enum ValueType {
  /** Any scalar, kept as text. */
  STRING,
  /** A whole number, as {@link Long}. */
  INTEGER,
  /** A decimal number, as {@link java.math.BigDecimal}. */
  DECIMAL,
  /** A decimal number from 0 to 1, as {@link Double}. */
  RATIO,
  /** {@code true} or {@code false}, as {@link Boolean}. */
  BOOLEAN,
  /** A dotted package name, such as {@code org.acme.integ}, as text. */
  PACKAGE,
  /** One of the key's choices, as text. */
  CHOICE,
  /** A list of scalars, as a {@code List<String>}. */
  LIST,
  /** A map of scalars, as a {@code Map<String, String>} sorted by key. */
  SETTINGS
}
