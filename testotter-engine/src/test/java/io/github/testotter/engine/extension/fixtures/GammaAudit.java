package io.github.testotter.engine.extension.fixtures;

/** Test extension gamma. */
public final class GammaAudit extends RecordingAuditSink {

  /** Creates the extension. */
  public GammaAudit() {
    super("gamma", 1, "[1.0,2.0)");
  }
}
