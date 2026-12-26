package io.github.testotter.core.steering;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

/** Steering file errors carry the file line (LLD §7.1, T2.1). */
class SteeringParserErrorsTest {

  private static InvalidSteeringException failure(final String content) {
    return catchThrowableOfType(
        InvalidSteeringException.class, () -> SteeringParserTest.parse(content));
  }

  @Test
  void unknownLintCheckTypeIsAnErrorWithFileAndLine() {
    final InvalidSteeringException e =
        failure(
            """
            ---
            id: assertj
            rules:
              - id: assertj.no-hamcrest
                lint: { forbidImprot: "org.hamcrest.*" }
            ---
            """);

    assertThat(e.code()).isEqualTo("TOE-201");
    assertThat(e.hint()).contains("LLD §7.1");
    assertThat(e.errors())
        .containsExactly(
            new SteeringError(
                "steering/x.md",
                5,
                "unknown lint check 'forbidImprot' (expected forbidImport, forbidCall,"
                    + " forbidAnnotation, requireImport or maxTimeoutSeconds)"));
    assertThat(e)
        .hasMessage(
            "invalid steering file:\nsteering/x.md:5: unknown lint check 'forbidImprot' (expected"
                + " forbidImport, forbidCall, forbidAnnotation, requireImport or"
                + " maxTimeoutSeconds)");
  }

  @Test
  void reportsEveryProblemInLineOrder() {
    final InvalidSteeringException e = failure("---\noptional: maybe\nid: Bad\ncolour: red\n---\n");

    assertThat(e.errors())
        .extracting(SteeringError::line, SteeringError::message)
        .containsExactly(
            org.assertj.core.groups.Tuple.tuple(2, "'optional' must be true or false"),
            org.assertj.core.groups.Tuple.tuple(
                3, "'id' must be lower-case words joined by '.' or '-': 'Bad'"),
            org.assertj.core.groups.Tuple.tuple(4, "unknown key 'colour'"));
  }

  @Test
  void documentErrorsKeepTheYamlCause() {
    assertThat(failure("---\nid: [a\n---\n")).hasCauseInstanceOf(RuntimeException.class);
    assertThat(failure("---\n? [a]\n: b\n---\n")).hasCauseInstanceOf(RuntimeException.class);
  }

  static Stream<Arguments> documentErrors() {
    return Stream.of(
        Arguments.of("", 1, "a steering file must start with front matter (---)"),
        Arguments.of(
            "# no front matter\n", 1, "a steering file must start with front matter (---)"),
        Arguments.of("---\nid: a1\n", 1, "front matter has no closing ---"),
        Arguments.of("---\nid: a1\nrules: [\n---\n", 3, "malformed YAML: "),
        Arguments.of("---\n? [a]\n: b\n---\n", 1, "malformed YAML: "),
        Arguments.of("---\n- a1\n---\n", 2, "front matter must be a YAML mapping"),
        Arguments.of("---\n---\n", 2, "front matter must be a YAML mapping"));
  }

  @ParameterizedTest
  @MethodSource("documentErrors")
  void rejectsMalformedDocuments(final String content, final int line, final String message) {
    final SteeringError error = failure(content).errors().get(0);

    assertThat(error.line()).isEqualTo(line);
    assertThat(error.message()).startsWith(message);
  }

  static Stream<Arguments> keyErrors() {
    return Stream.of(
        Arguments.of("title: T\n", 2, "missing key 'id'"),
        Arguments.of("id:\n", 2, "missing key 'id'"),
        Arguments.of("id: [a]\n", 2, "'id' must be a string"),
        Arguments.of("id: clause.refund\n", 2, "rule-set IDs starting with 'clause.' are reserved"),
        Arguments.of("id: a1\ntitle: [t]\n", 3, "'title' must be a string"),
        Arguments.of("id: a1\ntitle:\n", 3, "'title' must be a string"),
        Arguments.of("id: a1\nid: a2\n", 3, "duplicate key 'id'"),
        Arguments.of("id: a1\noptional: [true]\n", 3, "'optional' must be true or false"),
        Arguments.of("id: a1\nappliesTo: unit\n", 3, "'appliesTo' must be a list"),
        Arguments.of("id: a1\nappliesTo: []\n", 3, "'appliesTo' must name at least one level"),
        Arguments.of("id: a1\nappliesTo: [e2e]\n", 3, "unknown level 'e2e'"),
        Arguments.of("id: a1\nappliesTo: [[unit]]\n", 3, "'appliesTo' entries must be unit or"),
        Arguments.of("id: a1\noverrides: [Bad]\n", 3, "'overrides' must be lower-case words"),
        Arguments.of("id: a1\nrules: {}\n", 3, "'rules' must be a list"),
        Arguments.of("id: a1\nrules: [r1]\n", 3, "each rule must be a mapping"),
        Arguments.of("id: a1\nrules:\n  - lint: {forbidCall: a}\n", 4, "missing key 'id'"),
        Arguments.of("id: a1\nrules:\n  - id: r1\n    text: x\n", 5, "unknown rule key 'text'"),
        Arguments.of("id: a1\nrules:\n  - id: r1\n    id: r2\n", 5, "duplicate rule key 'id'"),
        Arguments.of("id: a1\nrules:\n  - id: r1\n  - id: r1\n", 5, "duplicate rule ID 'r1'"),
        Arguments.of("id: a1\nrules:\n  - id: r1\n    lint: x\n", 5, "'lint' must be a mapping"),
        Arguments.of(
            "id: a1\nrules:\n  - id: r1\n    lint: {forbidCall: a, forbidImport: b}\n",
            5,
            "'lint' must be a mapping with exactly one check"),
        Arguments.of(
            "id: a1\nrules:\n  - id: r1\n    lint: {forbidCall: [a]}\n",
            5,
            "'forbidCall' must be a pattern string"),
        Arguments.of(
            "id: a1\nrules:\n  - id: r1\n    lint: {forbidCall: ' '}\n",
            5,
            "'forbidCall' must not be blank"),
        Arguments.of(
            "id: a1\nrules:\n  - id: r1\n    lint: {maxTimeoutSeconds: 0}\n",
            5,
            "'maxTimeoutSeconds' must be a positive integer"),
        Arguments.of(
            "id: a1\nrules:\n  - id: r1\n    lint: {maxTimeoutSeconds: '10'}\n",
            5,
            "'maxTimeoutSeconds' must be a positive integer"),
        Arguments.of(
            "id: a1\nrules:\n  - id: r1\n    lint: {maxTimeoutSeconds: 0x10}\n",
            5,
            "'maxTimeoutSeconds' must be a positive integer"),
        Arguments.of(
            "id: a1\nrules:\n  - id: r1\n    lint: {maxTimeoutSeconds: [1]}\n",
            5,
            "'maxTimeoutSeconds' must be a positive integer"));
  }

  @ParameterizedTest
  @MethodSource("keyErrors")
  void rejectsInvalidKeys(final String yaml, final int line, final String message) {
    final InvalidSteeringException e = failure("---\n" + yaml + "---\nbody\n");

    assertThat(e.errors()).hasSize(1);
    assertThat(e.errors().get(0).line()).isEqualTo(line);
    assertThat(e.errors().get(0).message()).startsWith(message);
  }
}
