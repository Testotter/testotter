package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.lang.SymbolLookup;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The TOL005 symbol lookup (LLD §6, §9.4, T3.1). */
class JavaSymbolsTest {

  @TempDir private Path dir;

  private SymbolLookup symbols() throws IOException {
    final Path classes = Files.createDirectories(dir.resolve("classes/org/lib"));
    Files.write(classes.resolve("Outer$Inner.class"), new byte[] {0});
    final Path jar = dir.resolve("lib.jar");
    try (OutputStream out = Files.newOutputStream(jar);
        ZipOutputStream zip = new ZipOutputStream(out)) {
      zip.putNextEntry(new ZipEntry("org/jar/Money.class"));
      zip.closeEntry();
    }
    return new JavaLanguageAdapter()
        .symbols(
            JavaFixture.layout(
                List.of(JavaFixture.fixtureMain()),
                List.of(dir.resolve("classes"), jar, dir.resolve("missing.jar"))));
  }

  @Test
  void findsClassesInSourcesDirectoriesAndJars() throws IOException {
    final SymbolLookup symbols = symbols();

    assertThat(symbols.classExists("com.acme.RefundService")).isTrue();
    assertThat(symbols.classExists("com.acme.RefundService.Window")).isTrue();
    assertThat(symbols.classExists("Root")).isTrue();
    assertThat(symbols.classExists("org.lib.Outer.Inner")).isTrue();
    assertThat(symbols.classExists("org.jar.Money")).isTrue();
    assertThat(symbols.classExists("org.jar.Money")).isTrue();
  }

  @Test
  void reportsUnknownClasses() throws IOException {
    final SymbolLookup symbols = symbols();

    assertThat(symbols.classExists("com.acme.Missing")).isFalse();
    assertThat(symbols.classExists("com.acme.RefundService.Missing")).isFalse();
    assertThat(symbols.classExists("org.lib.Outer")).isFalse();
  }

  @Test
  void anInvalidJarFails() throws IOException {
    final Path jar = Files.writeString(dir.resolve("bad.jar"), "not a zip");
    final SymbolLookup symbols =
        new JavaLanguageAdapter().symbols(JavaFixture.layout(List.of(), List.of(jar)));

    assertThat(
            catchThrowableOfType(TestotterException.class, () -> symbols.classExists("a.B")).code())
        .isEqualTo("TOE-302");
  }

  @Test
  void driversAndProbesComeFromTheSupportIndex() throws IOException {
    final SymbolLookup symbols =
        new JavaLanguageAdapter().symbols(JavaFixture.copyProject(dir.resolve("project")));

    assertThat(symbols.driverExists("payments")).isTrue();
    assertThat(symbols.driverExists("ledger")).isFalse();
    assertThat(symbols.probeExists("ledger")).isTrue();
    assertThat(symbols.probeExists("payments")).isFalse();
    assertThat(symbols.fixturesExists("payments-data")).isTrue();
    assertThat(symbols.fixturesExists("payments")).isFalse();
  }
}
