package io.github.testotter.core.lint;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@code lint --fix}: byte-preserving and idempotent (LLD §6, T1.5). */
class LintFixerTest {

  private static final String SPEC =
      """
      ---\r
      testotter: 1\r
      level: unit\r
      subject: com.acme.Refunds\r
      ---\r
      # Refunds\r
      \r
      ## REFUND-001 Partial refund\r
      Then  it is accepted\t\r
      \r
      ## Refund after 30 days\r
      Then it is rejected\r
      ## REFUND-012 Renamed\r
      <!-- testotter:renamed-from REFUND-002 -->\r
      Then it is renamed
      ## REFUND-013 Renamed inline
      Then ok <!-- testotter:renamed-from REFUND-003 --> <!-- x -->
      ## Without trailing newline\
      """;

  @TempDir private Path dir;

  private final LintFixture.Stubs stubs =
      new LintFixture.Stubs()
          .lockEntry("REFUND-012", "REFUND-002")
          .lockEntry("REFUND-013", "REFUND-003");

  private ParsedSpec read(final Path file) throws IOException {
    final String text = Files.readString(file, StandardCharsets.UTF_8);
    return SpecParser.parse(
        new SpecFile("specs/refund.md", file, text, FrontMatterParser.parse(text).orElseThrow()));
  }

  private List<String> lintAndFix(final Path file) throws IOException {
    final SpecSet specs = new SpecSet(List.of(read(file)));
    return LintFixer.fix(specs, new Linter(stubs.context()).lint(specs));
  }

  private static List<String> lines(final String text) {
    return Arrays.asList(text.split("\n", -1));
  }

  @Test
  void changesOnlyTheFixedLinesAndKeepsEveryOtherByte() throws IOException {
    final Path file = dir.resolve("refund.md");
    Files.writeString(file, SPEC, StandardCharsets.UTF_8);

    assertThat(lintAndFix(file)).containsExactly("specs/refund.md");

    final List<String> before = new ArrayList<>(lines(SPEC));
    final List<String> after = lines(Files.readString(file, StandardCharsets.UTF_8));
    before.set(10, "## REFUND-014 Refund after 30 days\r");
    before.remove(13);
    before.set(15, "Then ok  <!-- x -->");
    before.set(16, "## REFUND-015 Without trailing newline");
    assertThat(after).isEqualTo(before);
  }

  @Test
  void runningTwiceIsIdempotent() throws IOException {
    final Path file = dir.resolve("refund.md");
    Files.writeString(file, SPEC, StandardCharsets.UTF_8);
    lintAndFix(file);
    final String once = Files.readString(file, StandardCharsets.UTF_8);

    assertThat(lintAndFix(file)).isEmpty();
    assertThat(Files.readString(file, StandardCharsets.UTF_8)).isEqualTo(once);
  }

  @Test
  void specsWithoutFixesAreNotWritten() throws IOException {
    final Path file = dir.resolve("clean.md");
    Files.writeString(file, LintFixture.UNIT + "## Refund\n", StandardCharsets.UTF_8);
    final ParsedSpec spec =
        SpecParser.parse(
            new SpecFile(
                "specs/1.md",
                file,
                Files.readString(file),
                FrontMatterParser.parse(Files.readString(file)).orElseThrow()));
    final SpecSet specs = new SpecSet(List.of(spec));

    assertThat(LintFixer.fix(specs, new Linter(stubs.context()).lint(specs))).isEmpty();
  }

  @Test
  void applyRejectsConflictingOrMissingLines() {
    assertThatIllegalArgumentException()
        .isThrownBy(() ->
            LintFixer.apply(
                "a\nb\n", List.of(new Fix(1, Optional.empty()), new Fix(1, Optional.of("x")))))
        .withMessage("two fixes for line 1");
    assertThatIllegalArgumentException()
        .isThrownBy(() -> LintFixer.apply("a\nb", List.of(new Fix(3, Optional.empty()))))
        .withMessage("no line 3");
  }

  @Test
  void applyKeepsMixedLineTerminators() {
    assertThat(
            LintFixer.apply(
                "a\r\nb\rc\nd",
                List.of(new Fix(2, Optional.of("B")), new Fix(4, Optional.empty()))))
        .isEqualTo("a\r\nB\rc\n");
  }
}
