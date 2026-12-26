package io.github.testotter.core.coverage;

import static io.github.testotter.core.coverage.CoverageJsonReaderTest.CLAUSE;
import static io.github.testotter.core.coverage.CoverageJsonReaderTest.document;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import io.github.testotter.model.TestotterException;
import org.junit.jupiter.api.Test;

/** Malformed {@code coverage.json} documents are {@code TOE-503} (LLD §11.3, §17). */
class CoverageJsonReaderErrorsTest {

  private static String problem(final String json) {
    final TestotterException error =
        catchThrowableOfType(TestotterException.class, () -> CoverageJson.read(json));
    assertThat(error.code()).isEqualTo(CoverageErrors.MALFORMED_JSON);
    return error.getMessage();
  }

  @Test
  void invalidJsonIsMalformed() {
    assertThat(problem("{")).startsWith("malformed coverage.json: not valid JSON");
  }

  @Test
  void anotherFormatIsMalformed() {
    assertThat(problem("{\"testotterCoverage\": 2, \"specs\": []}"))
        .contains("expected \"testotterCoverage\": 1, found 2");
    assertThat(problem("{\"specs\": []}")).contains("found null");
    assertThat(problem("{\"testotterCoverage\": \"1\", \"specs\": []}")).contains("found \"1\"");
  }

  @Test
  void missingOrMistypedFieldsAreMalformed() {
    assertThat(problem("{\"testotterCoverage\": 1}")).contains("\"specs\" must be a list");
    assertThat(problem("{\"testotterCoverage\": 1, \"specs\": [{\"path\": 3, \"clauses\": []}]}"))
        .contains("\"path\" must be a string");
    assertThat(problem(document(CLAUSE.replace("\"lines\": {", "\"x\": {"))))
        .contains("\"lines\" must be an object");
    assertThat(problem(document(CLAUSE.replace("\"HEADING\"", "1"))))
        .contains("\"lines.1\" must be a string");
    assertThat(problem(document(CLAUSE.replace("[3]", "[\"3\"]"))))
        .contains("\"assertedThenLines\" must be a list of line numbers");
    assertThat(problem(document(CLAUSE.replace("\"file\": null", "\"file\": 4"))))
        .contains("\"file\" must be a string");
  }

  @Test
  void fieldsOfTheWrongKindAreMalformed() {
    assertThat(problem("{\"testotterCoverage\": 1, \"specs\": {}}"))
        .contains("\"specs\" must be a list");
    assertThat(problem(document(CLAUSE.replace("{\"1\": \"HEADING\", \"3\": \"THEN\"}", "[]"))))
        .contains("\"lines\" must be an object");
    assertThat(problem(document(CLAUSE.replace("\"state\": \"IN_SYNC\",", ""))))
        .contains("\"state\" must be a string");
    assertThat(problem(document(CLAUSE.replace("\"result\": \"PASSED\",", ""))))
        .contains("\"result\" must be a string");
  }

  @Test
  void invalidValuesAreMalformed() {
    assertThat(problem(document(CLAUSE.replace("REFUND-001", "nope"))))
        .contains("invalid clause ID \"nope\"");
    assertThat(problem(document(CLAUSE.replace("IN_SYNC", "SYNCED"))))
        .contains("unknown VerifyState \"SYNCED\"");
    assertThat(problem(document(CLAUSE.replace("\"1\": \"HEADING\"", "\"one\": \"HEADING\""))))
        .contains("line \"one\" is not a number");
  }
}
