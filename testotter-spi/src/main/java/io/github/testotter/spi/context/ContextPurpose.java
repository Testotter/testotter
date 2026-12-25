package io.github.testotter.spi.context;

/** Why a file is read into a generation context (LLD §10.2). */
public enum ContextPurpose {
  /** The subject of a unit spec. */
  SUBJECT,
  /** Support code, including drivers and probes. */
  SUPPORT,
  /** An existing managed test class, for style continuity. */
  MANAGED_TEST
}
