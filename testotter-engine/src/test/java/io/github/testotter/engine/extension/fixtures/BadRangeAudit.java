package io.github.testotter.engine.extension.fixtures;

/** Test extension bad-range. */
public final class BadRangeAudit extends RecordingAuditSink {

  /** Creates the extension. */
  public BadRangeAudit() {
    super("bad-range", 0, "1.0");
  }
}
