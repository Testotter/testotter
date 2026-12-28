package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.ExtensionContext;
import io.github.testotter.spi.audit.AuditRecord;
import io.github.testotter.spi.audit.AuditSink;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Contract for an {@link AuditSink} (LLD §29): records are written in the order they are given, and
 * a sink without {@code includeBodies: true} never writes the content of the context files. The
 * implementing test returns what the sink has written with {@link #written(AuditSink)}.
 */
// The checks are public: they are API that extension projects inherit from another package.
@SuppressWarnings("PMD.JUnitJupiterTestShouldBePackagePrivate")
public abstract class AuditSinkContract extends ExtensionContract<AuditSink> {

  /** Content of the context file that must never reach the audit output. */
  private static final String BODY = "class Body { String secretBodyMarker = \"tck-body\"; }";

  /** Creates the contract. */
  protected AuditSinkContract() {
    super();
  }

  /**
   * Returns the audit sink under test.
   *
   * @return the audit sink under test
   */
  @Override
  protected abstract AuditSink extension();

  /**
   * Returns everything a sink has written so far, such as the content of its file.
   *
   * @param sink a sink returned by {@link #extension()}
   * @return the written text, empty if nothing was written
   * @throws IOException if the output cannot be read
   */
  protected abstract String written(AuditSink sink) throws IOException;

  /** Records appear in the output in the order they were given. */
  @Test
  public void recordsAreWrittenInOrder() throws IOException {
    final AuditSink sink = initialised();
    for (final String clause : List.of("tck-order-1", "tck-order-2", "tck-order-3")) {
      sink.record(record(clause, List.of()));
    }
    final String output = written(sink);
    final int first = output.indexOf("tck-order-1");
    final int second = output.indexOf("tck-order-2");
    final int third = output.indexOf("tck-order-3");
    assertThat(first).as("first record").isNotNegative();
    assertThat(second).as("second record after the first").isGreaterThan(first);
    assertThat(third).as("third record after the second").isGreaterThan(second);
  }

  /** The content of the context files is not written. */
  @Test
  public void contextFileBodiesAreNotWritten(@TempDir final Path dir) throws IOException {
    assertThat(writtenWithContextFile(dir)).as("audit output").doesNotContain("secretBodyMarker");
  }

  /** Records a call whose context file exists, and returns what the sink wrote. */
  private String writtenWithContextFile(final Path dir) throws IOException {
    final Path file = dir.resolve("Body.java");
    try {
      Files.writeString(file, BODY, StandardCharsets.UTF_8);
      final AuditSink sink = initialised();
      sink.record(record("tck-body", List.of(file.toAbsolutePath().toString().replace('\\', '/'))));
      return written(sink);
    } finally {
      Files.deleteIfExists(file);
    }
  }

  private AuditSink initialised() {
    final AuditSink sink = extension();
    sink.init(new ExtensionContext(sink.id(), Map.of()));
    return sink;
  }

  private static AuditRecord record(final String clause, final List<String> contextFiles) {
    return new AuditRecord(
        Instant.parse("2026-01-01T00:00:00Z"),
        "0.1.0",
        "generate",
        "tck-user",
        "tck-project",
        List.of(clause),
        "scripted",
        "scripted-model",
        contextFiles,
        0,
        100,
        50,
        BigDecimal.ZERO,
        "accepted",
        Optional.empty());
  }
}
