package io.github.testotter.engine.extension.fixtures;

import io.github.testotter.spi.credentials.Credential;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.util.Optional;

/** Test extension that implements two SPIs. */
public final class MultiExtension extends RecordingAuditSink implements CredentialProvider {

  /** Creates the extension. */
  public MultiExtension() {
    super("multi", 0, "[1.0,2.0)");
  }

  @Override
  public Optional<Credential> resolve(final String name) {
    return Optional.empty();
  }
}
