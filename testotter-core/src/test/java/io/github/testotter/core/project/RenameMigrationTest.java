package io.github.testotter.core.project;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.SourceRange;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Proxy;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The rename migration shared by lock and generate (LLD §12.5). */
class RenameMigrationTest {

  private static final ClauseId OLD = new ClauseId("REFUND-001");
  private static final ClauseId NEW = new ClauseId("REFUND-009");

  @TempDir Path dir;

  /** An adapter whose renameClause puts the new ID in place of the old one. */
  private static LanguageAdapter renaming() {
    return (LanguageAdapter)
        Proxy.newProxyInstance(
            Thread.currentThread().getContextClassLoader(),
            new Class<?>[] {LanguageAdapter.class},
            (proxy, method, args) -> {
              final DiscoveredTest test = (DiscoveredTest) args[0];
              return Files.readString(test.file(), StandardCharsets.UTF_8)
                  .replace(OLD.value(), ((ClauseId) args[1]).value());
            });
  }

  private static DiscoveredTest test(final Path file) {
    return new DiscoveredTest(
        "com.acme.ASpecTest#a",
        file,
        new SourceRange(1, 1),
        true,
        Optional.of(OLD),
        Optional.of("specs/a.md"),
        Optional.empty(),
        Optional.empty());
  }

  @Test
  void rewriteWritesTheAdaptersText() throws IOException {
    final Path file = dir.resolve("ASpecTest.java");
    Files.writeString(file, "@TestotterClause(\"REFUND-001\")\n", StandardCharsets.UTF_8);

    RenameMigration.rewrite(renaming(), test(file), NEW);

    assertThat(Files.readString(file, StandardCharsets.UTF_8))
        .isEqualTo("@TestotterClause(\"REFUND-009\")\n");
  }

  @Test
  void aFileThatCannotBeWrittenFails() throws IOException {
    final Path file = Files.createDirectories(dir.resolve("ASpecTest.java"));
    final LanguageAdapter adapter =
        (LanguageAdapter)
            Proxy.newProxyInstance(
                Thread.currentThread().getContextClassLoader(),
                new Class<?>[] {LanguageAdapter.class},
                (proxy, method, args) -> "text");
    final DiscoveredTest test = test(file);

    assertThatThrownBy(() -> RenameMigration.rewrite(adapter, test, NEW))
        .isInstanceOf(UncheckedIOException.class)
        .hasMessageStartingWith("cannot write ");
  }

  @Test
  void theMigratedEntryKeepsEverythingButTheTestHashAndPreviousIds() {
    final Provenance provenance =
        new Provenance(
            "scripted", "m", "junit-unit@1", "s", "u", "p", false, Instant.EPOCH, "0.2.0");
    final LockEntry old =
        new LockEntry(
            "c",
            "i",
            "com.acme.ASpecTest#a",
            "t1",
            List.of(2),
            List.of(new ClauseId("REFUND-000")),
            provenance,
            Optional.empty());

    assertThat(RenameMigration.migrated(old, OLD, "t2"))
        .isEqualTo(
            new LockEntry(
                "c",
                "i",
                "com.acme.ASpecTest#a",
                "t2",
                List.of(2),
                List.of(new ClauseId("REFUND-000"), OLD),
                provenance,
                Optional.empty()));
  }
}
