package io.github.testotter.core.verify;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code verify.json} (LLD §12.4, T4.2). */
class VerifyJsonTest {

  private static final LocalDate DAY = LocalDate.of(2027, 1, 15);

  private static String golden(final String name) throws IOException {
    try (InputStream in = VerifyJsonTest.class.getResourceAsStream("/golden/verify/" + name)) {
      return new String(in.readAllBytes(), StandardCharsets.UTF_8);
    }
  }

  private static VerifyReport judge(final VerifyResult result, final VerifyPolicy policy) {
    return VerifyReport.judge(result, policy, ReportFixture.at(DAY));
  }

  @Test
  void verifyJsonMatchesTheGoldenFile() throws IOException {
    assertThat(VerifyJson.toJson(judge(ReportFixture.everyState(), VerifyPolicy.defaults())))
        .isEqualTo(golden("verify.json"));
  }

  @Test
  void verifyJsonIsWrittenWithUnixLineBreaks(@TempDir final Path dir) throws IOException {
    final Path file = dir.resolve("build/testotter/verify/verify.json");

    VerifyJson.write(file, judge(ReportFixture.hldExample(), VerifyPolicy.defaults()));

    final String text = Files.readString(file, StandardCharsets.UTF_8);
    assertThat(text).doesNotContain("\r").endsWith("}\n").contains("\"failed\" : true");
  }
}
