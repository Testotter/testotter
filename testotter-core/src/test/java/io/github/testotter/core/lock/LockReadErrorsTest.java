package io.github.testotter.core.lock;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Invalid lock files fail with a code and a hint (LLD §11.1, §17, T2.3). */
class LockReadErrorsTest {

  private static final String FILE = "testotter/locks/specs/payment/refund.md.lock.json";

  private static TestotterException failure(final String json) {
    return catchThrowableOfType(TestotterException.class, () -> LockJson.read(FILE, json));
  }

  @Test
  void aSchemaVersionMismatchExplainsHowToRecover() throws IOException {
    final TestotterException e =
        failure(LockFixture.golden().replace("\"testotterLock\": 1", "\"testotterLock\": 2"));

    assertThat(e.code()).isEqualTo("TOE-101");
    assertThat(e).hasMessage(FILE + " has lock format 2, expected 1");
    assertThat(e.hint()).contains("testotterGenerate --relock").contains("delete the lock file");
    assertThat(failure("{}").code()).isEqualTo("TOE-101");
    assertThat(failure("{\"testotterLock\": \"1\"}").code()).isEqualTo("TOE-101");
  }

  static Stream<Arguments> malformed() {
    return Stream.of(
        Arguments.of("\"spec\": \"specs/payment/refund.md\",", "", "missing field 'spec'"),
        Arguments.of(
            "\"spec\": \"specs/payment/refund.md\"", "\"spec\": 1", "'spec' must be a string"),
        Arguments.of("\"clauses\": {", "\"clauses\": [], \"x\": {", "'clauses' must be an object"),
        Arguments.of(
            "\"REFUND-010\": {", "\"refund-10\": {", "'clauses.refund-10' is not a clause ID"),
        Arguments.of(
            "\"contextBodies\": false",
            "\"contextBodies\": 0",
            "'clauses.REFUND-003.provenance.contextBodies' must be true or false"),
        Arguments.of(
            "\"assertedThenSteps\": [2, 3]",
            "\"assertedThenSteps\": 2",
            "'clauses.REFUND-003.assertedThenSteps' must be an array"),
        Arguments.of(
            "\"assertedThenSteps\": [2, 3]",
            "\"assertedThenSteps\": [\"2\"]",
            "'clauses.REFUND-003.assertedThenSteps' entries must be integers"),
        Arguments.of(
            "\"previousIds\": [\"REFUND-002\"]",
            "\"previousIds\": [\"old\"]",
            "'clauses.REFUND-003.previousIds' entries must be clause IDs"),
        Arguments.of(
            "\"previousIds\": [\"REFUND-002\"]",
            "\"previousIds\": [2]",
            "'clauses.REFUND-003.previousIds' entries must be clause IDs"),
        Arguments.of(
            "\"generatedAt\": \"2026-12-19T10:40:00Z\"",
            "\"generatedAt\": \"yesterday\"",
            "'clauses.REFUND-003.provenance.generatedAt' must be an ISO-8601 instant: yesterday"),
        Arguments.of(
            "\"review\": null", "\"review\": 1", "'clauses.REFUND-003.review' must be an object"),
        Arguments.of(
            "\"verdict\": \"consistent\"",
            "\"verdict\": \"fine\"",
            "'clauses.REFUND-010.review.verdict' must be consistent, inconsistent or unsure"));
  }

  @ParameterizedTest
  @MethodSource("malformed")
  void malformedFilesNameTheField(final String from, final String to, final String problem)
      throws IOException {
    final TestotterException e = failure(LockFixture.golden().replace(from, to));

    assertThat(e.code()).isEqualTo("TOE-102");
    assertThat(e).hasMessage("malformed " + FILE + ": " + problem);
    assertThat(e.hint()).contains("restore the file from version control");
  }

  @Test
  void invalidJsonIsMalformed() {
    assertThat(failure("{\"testotterLock\": ").code()).isEqualTo("TOE-102");
    assertThat(failure("[1]")).hasMessage("malformed " + FILE + ": expected a JSON object");
    assertThat(failure("").code()).isEqualTo("TOE-102");
  }
}
