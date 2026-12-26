package io.github.testotter.engine.extension.fixtures;

/** Test extension that ServiceLoader cannot create. */
public final class NoDefaultConstructorAudit extends RecordingAuditSink {

  /**
   * Creates the extension.
   *
   * @param id the ID
   */
  public NoDefaultConstructorAudit(final String id) {
    super(id, 0, "[1.0,2.0)");
  }
}
