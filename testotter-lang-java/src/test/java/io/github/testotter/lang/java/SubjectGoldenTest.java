package io.github.testotter.lang.java;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

/** Canonical subject text (LLD §9.4, T3.1). */
class SubjectGoldenTest {

  private static String golden(final String name) throws IOException {
    try (InputStream in = SubjectGoldenTest.class.getResourceAsStream("/golden/subject/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  @ParameterizedTest
  @CsvSource({
    "com.acme.RefundService, RefundService.txt",
    "com.acme.Shapes, Shapes.txt",
    "com.acme.RefundService.Window, RefundService.Window.txt",
    "Root, Root.txt"
  })
  void fixtureClassMatchesTheGoldenFile(final String subject, final String golden)
      throws IOException {
    assertThat(
            new JavaLanguageAdapter()
                .describeSubject(
                    JavaFixture.unit(subject), JavaFixture.layout(JavaFixture.fixtureMain()))
                .canonicalText())
        .isEqualTo(golden(golden));
  }
}
