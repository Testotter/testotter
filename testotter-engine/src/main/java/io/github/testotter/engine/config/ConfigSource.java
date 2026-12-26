package io.github.testotter.engine.config;

import java.util.Objects;

/**
 * Where an effective value comes from (LLD §26.2).
 *
 * @param kind the resolution step
 * @param location {@code default}, {@code <file>:<line>} or the front end, such as {@code cli}
 */
public record ConfigSource(Kind kind, String location) {

  /** The resolution steps, in order. */
  public enum Kind {
    /** A built-in default. */
    DEFAULT,
    /** The configuration file. */
    FILE,
    /** A front-end override (Gradle DSL, CLI option). */
    OVERRIDE
  }

  /** The source of every built-in default. */
  public static final ConfigSource DEFAULT = new ConfigSource(Kind.DEFAULT, "default");

  /** Rejects missing components. */
  public ConfigSource {
    Objects.requireNonNull(kind, "kind");
    Objects.requireNonNull(location, "location");
  }

  @Override
  public String toString() {
    return location;
  }
}
