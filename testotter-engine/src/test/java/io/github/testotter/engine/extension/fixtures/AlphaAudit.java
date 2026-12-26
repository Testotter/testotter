package io.github.testotter.engine.extension.fixtures;

/** Test extension alpha. */
public final class AlphaAudit extends RecordingAuditSink {

  /** Creates the extension. */
  public AlphaAudit() {
    super("alpha", 2, "[1.0,2.0)");
  }
}
