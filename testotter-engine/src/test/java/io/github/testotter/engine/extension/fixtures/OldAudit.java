package io.github.testotter.engine.extension.fixtures;

/** Test extension old. */
public final class OldAudit extends RecordingAuditSink {

  /** Creates the extension. */
  public OldAudit() {
    super("old", 0, "[0.1,0.2)");
  }
}
