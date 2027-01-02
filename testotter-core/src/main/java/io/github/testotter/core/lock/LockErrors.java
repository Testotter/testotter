package io.github.testotter.core.lock;

import io.github.testotter.model.TestotterException;

/** Error codes of the lock and baseline files (LLD §11, §17). */
public final class LockErrors {

  /** A lock or baseline file has an unsupported format version. */
  public static final String SCHEMA_MISMATCH = "TOE-101";

  /** A lock or baseline file is not valid JSON or misses a field. */
  public static final String MALFORMED = "TOE-102";

  /** A lock or baseline file cannot be read or written. */
  public static final String IO_FAILED = "TOE-103";

  private LockErrors() {}

  static TestotterException malformed(
      final String file, final String problem, final Throwable cause) {
    return new TestotterException(
        MALFORMED,
        "malformed " + file + ": " + problem,
        "restore the file from version control, or delete it and run testotterGenerate",
        cause);
  }

  static TestotterException ioFailed(final String file, final Exception cause) {
    return new TestotterException(
        IO_FAILED,
        "cannot access " + file + ": " + cause.getMessage(),
        "check that the file and its directory are readable and writable",
        cause);
  }
}
