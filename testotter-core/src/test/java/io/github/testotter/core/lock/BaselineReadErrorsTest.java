package io.github.testotter.core.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Invalid baseline files fail with a code and a hint (LLD §11.2, §17, T2.4). */
class BaselineReadErrorsTest {

  @TempDir private Path dir;

  private TestotterException failure(final String json) throws IOException {
    final Path file = Files.writeString(dir.resolve("baseline.json"), json, StandardCharsets.UTF_8);
    return catchThrowableOfType(
        TestotterException.class, () -> new BaselineStore(file, "testotter/baseline.json").read());
  }

  @Test
  void aSchemaVersionMismatchExplainsHowToRecover() throws IOException {
    final TestotterException e =
        failure(
            BaselineStoreTest.golden()
                .replace("\"testotterBaseline\": 1", "\"testotterBaseline\": 2"));

    assertThat(e.code()).isEqualTo("TOE-101");
    assertThat(e).hasMessage("testotter/baseline.json has baseline format 2, expected 1");
    assertThat(e.hint()).isEqualTo("recreate the baseline with testotterBaseline");
    assertThat(failure("{\"tests\": []}").code()).isEqualTo("TOE-101");
    assertThat(failure("{\"testotterBaseline\": true}").code()).isEqualTo("TOE-101");
  }

  static Stream<Arguments> malformed() {
    return Stream.of(
        Arguments.of(
            "\"createdAt\": \"2026-12-19T10:00:00Z\"",
            "\"createdAt\": \"today\"",
            "'createdAt' must be an ISO-8601 instant: today"),
        Arguments.of(
            "\"createdAt\": \"2026-12-19T10:00:00Z\",",
            "\"other\": 1,",
            "missing field 'createdAt'"),
        Arguments.of("\"com.acme.LegacyTest#bar\"", "7", "'tests' entries must be strings"),
        Arguments.of("\"tests\": [", "\"tests\": {}, \"x\": [", "'tests' must be an array"));
  }

  @ParameterizedTest
  @MethodSource("malformed")
  void malformedFilesNameTheField(final String from, final String to, final String problem)
      throws IOException {
    final TestotterException e = failure(BaselineStoreTest.golden().replace(from, to));

    assertThat(e.code()).isEqualTo("TOE-102");
    assertThat(e).hasMessage("malformed testotter/baseline.json: " + problem);
  }

  @Test
  void invalidJsonIsMalformed() throws IOException {
    assertThat(failure("{").code()).isEqualTo("TOE-102");
    assertThat(failure("[]"))
        .hasMessage("malformed testotter/baseline.json: expected a JSON object");
  }
}
