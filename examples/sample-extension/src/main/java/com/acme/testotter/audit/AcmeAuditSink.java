package com.acme.testotter.audit;

import com.acme.testotter.Acme;
import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.List;
import java.util.concurrent.locks.Lock;
import java.util.concurrent.locks.ReentrantLock;
import java.util.regex.Pattern;

/**
 * Appends one tab-separated line per audit record to a file (ID {@code acme-audit}). The setting
 * {@code file} names the file; a relative path is resolved against the project directory (the
 * working directory when the engine passes none), and the default is {@code
 * build/acme-audit/audit.tsv}. Columns: timestamp, operation, outcome, adapter, model, clause IDs
 * (comma-separated), redactions, input tokens, output tokens, cost in USD, denial reason (empty
 * unless denied). Tabs and line breaks inside values become spaces. Lines end with {@code \n} and
 * are UTF-8.
 */
public final class AcmeAuditSink implements AuditSink {

  /** The extension ID. */
  public static final String EXTENSION_ID = "acme-audit";

  /** The file written when the setting {@code file} is not set. */
  public static final Path DEFAULT_FILE = Path.of("build/acme-audit/audit.tsv");

  private static final Pattern SEPARATORS = Pattern.compile("[\\t\\r\\n]");

  private final Lock lock = new ReentrantLock();
  private final Path defaultFile;
  private Path file;

  /** Creates the sink with the default file; {@code ServiceLoader} calls this constructor. */
  public AcmeAuditSink() {
    this(DEFAULT_FILE);
  }

  /**
   * Creates the sink with another default file, for tests.
   *
   * @param defaultFile the file written when the setting {@code file} is not set
   */
  public AcmeAuditSink(final Path defaultFile) {
    this.defaultFile = defaultFile;
    this.file = defaultFile;
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return Acme.SPI_RANGE;
  }

  /**
   * {@inheritDoc}
   *
   * @throws IllegalArgumentException if the setting {@code file} is blank
   */
  @Override
  public void init(final ExtensionContext context) {
    final String setting = context.settings().get("file");
    if (setting != null && setting.isBlank()) {
      throw new IllegalArgumentException("the setting 'file' must not be blank");
    }
    final Path named = setting == null ? defaultFile : Path.of(setting.strip());
    file = context.projectDir().map(dir -> dir.resolve(named)).orElse(named);
  }

  /**
   * {@inheritDoc}
   *
   * @throws UncheckedIOException if the file cannot be written
   */
  @Override
  public void record(final AuditRecord record) {
    final String line =
        String.join(
                "\t",
                List.of(
                        record.timestamp().toString(),
                        record.operation(),
                        record.outcome(),
                        record.adapterId(),
                        record.modelId(),
                        String.join(",", record.clauseIds()),
                        Integer.toString(record.redactions()),
                        Long.toString(record.inputTokens()),
                        Long.toString(record.outputTokens()),
                        record.costUsd().toPlainString(),
                        record.denialReason().orElse(""))
                    .stream()
                    .map(value -> SEPARATORS.matcher(value).replaceAll(" "))
                    .toList())
            + "\n";
    lock.lock();
    try {
      Files.createDirectories(file.toAbsolutePath().getParent());
      Files.writeString(
          file, line, StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
    } catch (IOException e) {
      throw new UncheckedIOException("cannot write the Acme audit file " + file, e);
    } finally {
      lock.unlock();
    }
  }
}
