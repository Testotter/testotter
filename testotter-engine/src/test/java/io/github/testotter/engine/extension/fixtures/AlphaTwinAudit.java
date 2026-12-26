package io.github.testotter.engine.extension.fixtures;

/** Test extension alpha. */
public final class AlphaTwinAudit extends RecordingAuditSink {

  /** Creates the extension. */
  public AlphaTwinAudit() {
    super("alpha", 0, "[1.0,2.0)");
  }
}
