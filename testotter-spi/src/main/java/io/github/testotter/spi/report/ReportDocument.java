package io.github.testotter.spi.report;

import java.util.Objects;

/**
 * A report as JSON, identical to the file written under {@code build/testotter/} (LLD §23.6).
 *
 * @param json the JSON document
 */
public record ReportDocument(String json) {
  /** Rejects missing components and copies the collections. */
  public ReportDocument {
    Objects.requireNonNull(json, "json");
  }
}
