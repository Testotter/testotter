package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Clause renames rewrite only the ID literals of the test (LLD §12.5). */
class ClauseRenamerTest {

  private static final ClauseId NEW = new ClauseId("PAYOUT-007");

  @TempDir Path dir;

  private DiscoveredTest test(final String source) throws IOException {
    final Path root = dir.resolve("src/testotterTest/java");
    final Path file = root.resolve("com/acme/RefundSpecTest.java");
    Files.createDirectories(file.getParent());
    Files.writeString(file, source, StandardCharsets.UTF_8);
    final ProjectLayout layout =
        new ProjectLayout(
            dir, List.of(), List.of(), List.of(root), List.of(), List.of(), List.of());
    return new JavaLanguageAdapter().discoverTests(layout).tests().getFirst();
  }

  private static String source(final String annotations, final String newline) {
    return String.join(
        newline,
        "package com.acme;",
        "",
        "@TestotterSpec(\"specs/refund.md\")",
        "class RefundSpecTest {",
        "    // REFUND-001 stays in comments",
        annotations,
        "    void fullRefund() {",
        "        assertThat(\"REFUND-001\").isNotEmpty();",
        "    }",
        "}",
        "");
  }

  @Test
  void rewritesTheClauseAndTheDisplayNamePrefix() throws IOException {
    final String annotations =
        "    @Test\n    @TestotterClause(\"REFUND-001\")\n    @DisplayName(\"REFUND-001 full refund\")";

    final String renamed = ClauseRenamer.rename(test(source(annotations, "\n")), NEW);

    assertThat(renamed)
        .isEqualTo(
            source(
                "    @Test\n    @TestotterClause(\"PAYOUT-007\")\n"
                    + "    @DisplayName(\"PAYOUT-007 full refund\")",
                "\n"));
  }

  @Test
  void keepsWindowsLineEndingsAndOtherDisplayNames() throws IOException {
    final String annotations =
        "    @Test\r\n    @TestotterClause(value = \"REFUND-001\")\r\n"
            + "    @DisplayName(\"full refund\")";

    final String renamed = ClauseRenamer.rename(test(source(annotations, "\r\n")), NEW);

    assertThat(renamed)
        .isEqualTo(
            source(
                "    @Test\r\n    @TestotterClause(value = \"PAYOUT-007\")\r\n"
                    + "    @DisplayName(\"full refund\")",
                "\r\n"));
  }

  @Test
  void aTestWithoutAClauseLiteralCannotBeRenamed() throws IOException {
    final DiscoveredTest test = test(source("    @Test", "\n"));

    assertThatThrownBy(() -> ClauseRenamer.rename(test, NEW))
        .isInstanceOf(TestotterException.class)
        .hasMessageContaining("has no @TestotterClause with a string literal");
  }

  @Test
  void aMissingFileIsUnparseable() throws IOException {
    final DiscoveredTest test =
        test(source("    @Test\n    @TestotterClause(\"REFUND-001\")", "\n"));
    Files.delete(test.file());

    assertThatThrownBy(() -> new JavaLanguageAdapter().renameClause(test, NEW))
        .isInstanceOf(TestotterException.class)
        .extracting(e -> ((TestotterException) e).code())
        .isEqualTo("TOE-302");
  }
}
