package com.acme.testotter.audit;

import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.tck.AuditSinkContract;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;

/** The Acme audit sink passes its contract. */
class AcmeAuditSinkContractTest extends AuditSinkContract {

  @TempDir Path dir;

  @Override
  protected AuditSink extension() {
    return new AcmeAuditSink(dir.resolve("audit.tsv"));
  }

  @Override
  protected String written(final AuditSink sink) throws IOException {
    final Path file = dir.resolve("audit.tsv");
    return Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
  }
}
