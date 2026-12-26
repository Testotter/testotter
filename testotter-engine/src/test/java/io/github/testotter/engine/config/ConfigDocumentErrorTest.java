package io.github.testotter.engine.config;

import static io.github.testotter.engine.config.ConfigFileErrorTest.assertInvalid;

import org.junit.jupiter.api.Test;

/** Problems with the document as a whole (LLD §26.3). */
class ConfigDocumentErrorTest {

  @Test
  void missingFormatVersionIsReported() {
    assertInvalid("language: java\n")
        .hasMessageContaining(
            "testotter.yaml:1: missing required key testotter (the format version)");
  }

  @Test
  void unsupportedFormatVersionIsReported() {
    assertInvalid("language: java\ntestotter: 2\n")
        .hasMessageContaining("testotter.yaml:2: unsupported format version 2; expected 1");
  }

  @Test
  void documentThatIsNotAMappingIsReported() {
    assertInvalid("- testotter\n")
        .hasMessageContaining("testotter.yaml:1: expected a mapping with testotter: 1");
  }

  @Test
  void emptyDocumentIsReported() {
    assertInvalid("")
        .hasMessageContaining("testotter.yaml:1: expected a mapping with testotter: 1");
  }

  @Test
  void invalidYamlIsReportedWithItsLine() {
    assertInvalid("testotter: 1\nspecs: [a\nlanguage: java\n")
        .hasMessageContaining("testotter.yaml:3: invalid YAML:");
  }

  @Test
  void everyProblemIsReported() {
    assertInvalid("testotter: 1\nlanguag: java\ncoverage:\n  html: maybe\n")
        .hasMessage(
            """
            invalid configuration testotter.yaml:
            testotter.yaml:2: unknown key languag
            testotter.yaml:4: coverage.html: expected true or false\
            """);
  }
}
