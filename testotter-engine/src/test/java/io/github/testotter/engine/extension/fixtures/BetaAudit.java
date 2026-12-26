package io.github.testotter.engine.extension.fixtures;

/** Test extension beta. */
public final class BetaAudit extends RecordingAuditSink {

  /** Creates the extension. */
  public BetaAudit() {
    super("beta", 1, "[1.0,2.0)");
  }
}
