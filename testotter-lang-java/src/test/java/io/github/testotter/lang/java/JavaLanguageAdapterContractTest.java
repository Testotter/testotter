package io.github.testotter.lang.java;

import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.tck.LanguageAdapterContract;
import io.github.testotter.tck.SourceEdit;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

/**
 * The Java adapter passes {@link LanguageAdapterContract} on the {@code project} fixture (LLD §9.3,
 * §29): formatting, comments and {@code @DisplayName} keep the hashes; literals, assertions and
 * clause IDs change the test's hash; fields, lifecycle and helper methods change the fixture hash.
 */
class JavaLanguageAdapterContractTest extends LanguageAdapterContract {

  private static final String MANAGED = "src/testotterTest/java/com/acme/RefundSpecTest.java";

  @Override
  protected LanguageAdapter extension() {
    return new JavaLanguageAdapter();
  }

  @Override
  protected ProjectLayout fixtureProject(final Path dir) throws IOException {
    return JavaFixture.copyProject(dir);
  }

  @Override
  protected List<String> fixtureTestIds() {
    return List.of(
        "com.acme.RefundSpecTest#fullRefund",
        "com.acme.RefundSpecTest#lateRefund",
        "com.acme.LegacyTest#legacyBehaviour");
  }

  @Override
  protected List<SourceEdit> formattingEdits() {
    return List.of(
        SourceEdit.of(
            MANAGED,
            "assertTrue(service.refund(amount(\"10.00\"), 31).signum() == 0);",
            "assertTrue(\n            service.refund(amount( \"10.00\" ),31).signum()==0 );"),
        SourceEdit.of(MANAGED, "// the whole amount comes back", "/* everything */"),
        SourceEdit.of(MANAGED, "/** REFUND-001: full refund inside the window. */", ""),
        SourceEdit.of(MANAGED, "\"REFUND-001 full refund\"", "\"REFUND-001 refunds all\""),
        SourceEdit.of(MANAGED, "@DisplayName(\"Refunds\")", "@DisplayName(\"Refund rules\")"),
        SourceEdit.of(
            MANAGED,
            "        service = new RefundService(30);",
            "service=new RefundService( 30 ) ;"),
        SourceEdit.of(
            "src/test/java/com/acme/LegacyTest.java", "    @Test", "    // old\n    @Test"));
  }

  @Override
  protected List<SourceEdit> testEdits() {
    return List.of(
        new SourceEdit(MANAGED, "Money.of(\"10.00\"), 5)", "Money.of(\"10.00\"), 6)", fullRefund()),
        new SourceEdit(
            MANAGED, "signum() == 0", "signum() <= 0", "com.acme.RefundSpecTest#lateRefund"),
        new SourceEdit(
            MANAGED, "\"REFUND-002\"", "\"REFUND-009\"", "com.acme.RefundSpecTest#lateRefund"),
        new SourceEdit(
            "src/test/java/com/acme/LegacyTest.java",
            "RefundService(7)",
            "RefundService(8)",
            "com.acme.LegacyTest#legacyBehaviour"));
  }

  @Override
  protected List<SourceEdit> fixtureEdits() {
    return List.of(
        SourceEdit.of(
            MANAGED, "private RefundService service;", "private RefundService service = null;"),
        SourceEdit.of(MANAGED, "new RefundService(30)", "new RefundService(14)"),
        SourceEdit.of(
            MANAGED, "return new BigDecimal(text);", "return new BigDecimal(text).abs();"),
        SourceEdit.of(
            MANAGED, "@TestotterSpec(\"specs/refund.md\")", "@TestotterSpec(\"specs/refunds.md\")"),
        SourceEdit.of(MANAGED, "import java.util.List;", "import java.util.Collection;"));
  }

  private static String fullRefund() {
    return "com.acme.RefundSpecTest#fullRefund";
  }
}
