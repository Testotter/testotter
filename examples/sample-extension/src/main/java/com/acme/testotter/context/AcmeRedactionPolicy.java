package com.acme.testotter.context;

import com.acme.testotter.Acme;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * Redacts Acme customer IDs ({@code ACME-CUST-} and six digits) from everything sent to an agent
 * (ID {@code acme-redaction}). Each ID becomes {@value #REDACTED}, so a second pass changes
 * nothing. It admits every file and allows every context: the built-in {@code default} policy keeps
 * limiting files to {@code generate.contextAllowlist}.
 */
public final class AcmeRedactionPolicy implements ContextPolicy {

  /** The extension ID. */
  public static final String EXTENSION_ID = "acme-redaction";

  /** The replacement of a customer ID. */
  public static final String REDACTED = "[REDACTED]";

  private static final Pattern CUSTOMER_ID = Pattern.compile("\\bACME-CUST-\\d{6}\\b");

  /** Creates the policy; {@code ServiceLoader} calls this constructor. */
  public AcmeRedactionPolicy() {
    // Stateless.
  }

  @Override
  public String id() {
    return EXTENSION_ID;
  }

  @Override
  public String spiRange() {
    return Acme.SPI_RANGE;
  }

  @Override
  public FileDecision admitFile(final Path repoRelativePath, final ContextPurpose purpose) {
    return FileDecision.allow();
  }

  @Override
  public String transform(final String content, final ContentOrigin origin) {
    return CUSTOMER_ID.matcher(content).replaceAll(REDACTED);
  }

  @Override
  public ContextDecision review(final GenerationContextView context) {
    return ContextDecision.allow();
  }
}
