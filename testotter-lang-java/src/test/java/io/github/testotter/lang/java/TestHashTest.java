package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Imports in {@code testHash} and {@code fixtureHash} (LLD §9.3, T3.4). */
class TestHashTest {

  private static final String FULL = "com.acme.RefundSpecTest#fullRefund";
  private static final String LATE = "com.acme.RefundSpecTest#lateRefund";

  private final JavaLanguageAdapter adapter = new JavaLanguageAdapter();

  @TempDir private Path dir;

  private ProjectLayout layout;
  private Path managed;

  @BeforeEach
  void copyProject() throws IOException {
    layout = JavaFixture.copyProject(dir);
    managed = dir.resolve("src/testotterTest/java/com/acme/RefundSpecTest.java");
  }

  private Map<String, String> hashes() {
    final Map<String, String> hashes = new TreeMap<>();
    for (final DiscoveredTest test : adapter.discoverTests(layout).tests()) {
      hashes.put(test.id(), adapter.testHash(test));
    }
    hashes.put("fixture", adapter.fixtureHash(managed));
    return hashes;
  }

  private void edit(final String target, final String replacement) throws IOException {
    final String text = Files.readString(managed, StandardCharsets.UTF_8);
    assertThat(text).contains(target);
    Files.writeString(managed, text.replace(target, replacement), StandardCharsets.UTF_8);
  }

  @Test
  void aUsedImportChangesOnlyTheTestsThatUseIt() throws IOException {
    final Map<String, String> before = hashes();
    edit("import java.math.BigDecimal;", "import com.acme.money.BigDecimal;");
    final Map<String, String> after = hashes();

    assertThat(after.get(FULL)).isNotEqualTo(before.get(FULL));
    assertThat(after.get(LATE)).isEqualTo(before.get(LATE));
    assertThat(after.get("fixture")).isNotEqualTo(before.get("fixture"));
  }

  @Test
  void aStaticImportCountsForTheTestsThatCallIt() throws IOException {
    final Map<String, String> before = hashes();
    edit(
        "import static org.junit.jupiter.api.Assertions.assertTrue;",
        "import static org.assertj.core.api.Assertions.assertTrue;");
    final Map<String, String> after = hashes();

    assertThat(after.get(LATE)).isNotEqualTo(before.get(LATE));
    assertThat(after.get(FULL)).isEqualTo(before.get(FULL));
  }

  @Test
  void anUnusedImportChangesNoTestHash() throws IOException {
    final Map<String, String> before = hashes();
    edit("import java.util.List;", "import java.util.Collection;");
    final Map<String, String> after = hashes();

    assertThat(after.get(FULL)).isEqualTo(before.get(FULL));
    assertThat(after.get(LATE)).isEqualTo(before.get(LATE));
  }

  @Test
  void wildcardImportsAlwaysCount() throws IOException {
    edit("import java.util.List;", "import java.util.*;");
    final Map<String, String> before = hashes();
    edit("import java.util.*;", "import java.util.concurrent.*;");
    final Map<String, String> after = hashes();

    assertThat(after.get(FULL)).isNotEqualTo(before.get(FULL));
    assertThat(after.get(LATE)).isNotEqualTo(before.get(LATE));
  }

  @Test
  void aTestThatMovedSinceDiscoveryFails() throws IOException {
    final DiscoveredTest test = adapter.discoverTests(layout).tests().get(0);
    edit("    /** REFUND-001", "\n\n    /** REFUND-001");

    final TestotterException e =
        catchThrowableOfType(TestotterException.class, () -> adapter.testHash(test));

    assertThat(e.code()).isEqualTo("TOE-302");
    assertThat(e).hasMessageContaining("test " + FULL + " is not at line");
  }

  @Test
  void hashesHaveTheSha256Format() {
    assertThat(hashes().values()).allMatch(hash -> hash.matches("sha256:[0-9a-f]{64}"));
    assertThat(List.copyOf(hashes().values())).doesNotHaveDuplicates();
  }
}
