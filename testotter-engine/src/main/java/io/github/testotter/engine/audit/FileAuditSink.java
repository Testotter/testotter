package io.github.testotter.engine.audit;

import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Objects;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;

/**
 * Built-in audit sink appending one JSON line per record to {@code audit/audit.jsonl} under the
 * output directory (LLD §28.2). It writes only the record: no prompt or response bodies.
 */
public final class FileAuditSink implements AuditSink {

  /** The extension ID. */
  public static final String EXTENSION_ID = "audit-file";

  /** The audit file, relative to the output directory. */
  public static final String FILE = "audit/audit.jsonl";

  private final Path auditFile;
  private final Lock lock = new ReentrantLock();

  /**
   * Creates the sink.
   *
   * @param outputDir the output directory, normally {@code build/testotter}
   */
  public FileAuditSink(final Path outputDir) {
    this.auditFile = Objects.requireNonNull(outputDir, "outputDir").resolve(FILE);
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  /**
   * Appends the record as one line, creating the file and its directories.
   *
   * @param record the record
   * @throws UncheckedIOException if the file cannot be written
   */
  @Override
  public void record(final AuditRecord record) {
    final String line = AuditJson.toJson(record) + "\n";
    lock.lock();
    try {
      Files.createDirectories(auditFile.toAbsolutePath().getParent());
      Files.writeString(
          auditFile,
          line,
          StandardCharsets.UTF_8,
          StandardOpenOption.CREATE,
          StandardOpenOption.APPEND);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write " + auditFile, e);
    } finally {
      lock.unlock();
    }
  }
}
