package io.github.testotter.engine.extension.fixtures;

import io.github.testotter.spi.ExtensionContext;

/** Test extension whose initialisation fails. */
public final class FailingAudit extends RecordingAuditSink {

  /** Creates the extension. */
  public FailingAudit() {
    super("failing", 0, "[1.0,2.0)");
  }

  @Override
  public void init(final ExtensionContext context) {
    throw new IllegalStateException("missing setting endpoint");
  }
}
