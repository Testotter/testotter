package io.github.testotter.cli;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Every {@code TOE-nnn} code of the main sources is documented in {@code docs/errors.md} and in the
 * table of LLD §17, and neither documents a code that does not exist (plan T6.6).
 */
class ErrorCodesDocumentedTest {

  private static final Pattern IN_SOURCE = Pattern.compile("\"(TOE-\\d{3})\"");
  private static final Pattern HEADING = Pattern.compile("(?m)^## (TOE-\\d{3})$");
  private static final Pattern LLD_ROW = Pattern.compile("(?m)^\\| `(TOE-\\d{3})` \\|");

  private static Path repo() {
    return Path.of(System.getProperty("testotter.repoRoot"));
  }

  private static Set<String> codes(final Pattern pattern, final String text) {
    final Set<String> codes = new TreeSet<>();
    final Matcher matcher = pattern.matcher(text);
    while (matcher.find()) {
      codes.add(matcher.group(1));
    }
    return codes;
  }

  private static Set<String> sourceCodes() throws IOException {
    final Set<String> codes = new TreeSet<>();
    try (Stream<Path> files = Files.walk(repo())) {
      files
          .filter(file -> file.toString().endsWith(".java"))
          .filter(file -> CliPaths.slashes(repo().relativize(file)).matches("[^/]+/src/main/.*"))
          .forEach(file -> codes.addAll(codes(IN_SOURCE, TestFiles.readFile(file))));
    }
    return codes;
  }

  @Test
  void everyCodeIsInErrorsMd() throws IOException {
    final Set<String> source = sourceCodes();

    assertThat(source).contains("TOE-101", "TOE-401", "TOE-703");
    assertThat(codes(HEADING, TestFiles.readFile(repo().resolve("docs/errors.md"))))
        .isEqualTo(source);
  }

  @Test
  void everyCodeIsInTheLldTable() throws IOException {
    assertThat(codes(LLD_ROW, TestFiles.readFile(repo().resolve("docs/LLD.md"))))
        .isEqualTo(sourceCodes());
  }
}
