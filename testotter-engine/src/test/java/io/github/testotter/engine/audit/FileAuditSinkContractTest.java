package io.github.testotter.engine.audit;

import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.tck.AuditSinkContract;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.io.TempDir;

/** The built-in {@code audit-file} sink passes its contract. */
class FileAuditSinkContractTest extends AuditSinkContract {

  @TempDir Path outputDir;

  @Override
  protected AuditSink extension() {
    return new FileAuditSink(outputDir);
  }

  @Override
  protected String written(final AuditSink sink) throws IOException {
    final Path file = outputDir.resolve(FileAuditSink.FILE);
    return Files.exists(file) ? Files.readString(file, StandardCharsets.UTF_8) : "";
  }
}
