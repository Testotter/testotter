package io.github.testotter.core.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The baseline file (LLD §11.2, T2.4). */
class BaselineStoreTest {

  static final Baseline BASELINE =
      Baseline.of(
          Instant.parse("2026-12-19T10:00:00Z"),
          List.of(
              "com.acme.OtherTest#baz",
              "com.acme.LegacyTest#foo",
              "com.acme.LegacyTest#bar",
              "com.acme.LegacyTest#foo"));

  @TempDir private Path project;

  private BaselineStore store() {
    return new BaselineStore(
        project.resolve(BaselineStore.DEFAULT_PATH), BaselineStore.DEFAULT_PATH);
  }

  static String golden() throws IOException {
    try (InputStream in =
        BaselineStoreTest.class.getResourceAsStream("/golden/lock/baseline.json")) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  @Test
  void writesTestsInDeterministicOrder() throws IOException {
    store().write(BASELINE);

    assertThat(Files.readString(project.resolve("testotter/baseline.json"), StandardCharsets.UTF_8))
        .isEqualTo(golden());
  }

  @Test
  void writeThenReadRoundTripsAndRewritesIdentically() throws IOException {
    final BaselineStore store = store();
    store.write(BASELINE);
    final byte[] first = Files.readAllBytes(project.resolve("testotter/baseline.json"));

    final Baseline read = store.read().orElseThrow();
    store.write(read);

    assertThat(read).isEqualTo(BASELINE);
    assertThat(read.contains("com.acme.LegacyTest#bar")).isTrue();
    assertThat(read.contains("com.acme.NewTest#x")).isFalse();
    assertThat(Files.readAllBytes(project.resolve("testotter/baseline.json"))).isEqualTo(first);
  }

  @Test
  void aMissingBaselineIsEmpty() {
    assertThat(store().read()).isEmpty();
  }

  @Test
  void ioErrorsFailWithACode() throws IOException {
    Files.createDirectories(project.resolve("testotter/baseline.json"));
    final BaselineStore underFile =
        new BaselineStore(project.resolve("testotter/baseline.json/x"), "x");
    Files.writeString(project.resolve("plain"), "x");

    assertThat(catchThrowableOfType(TestotterException.class, () -> store().read()).code())
        .isEqualTo("TOE-103");
    assertThat(
            catchThrowableOfType(
                    TestotterException.class,
                    () -> new BaselineStore(project.resolve("plain/b.json"), "b").write(BASELINE))
                .code())
        .isEqualTo("TOE-103");
    assertThat(underFile.read()).isEmpty();
  }
}
