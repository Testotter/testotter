package io.github.testotter.tck.trivial;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.SourceRange;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.lang.CompileResult;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.PromptTemplate;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import io.github.testotter.spi.lang.SymbolLookup;
import io.github.testotter.spi.lang.TestDiscovery;
import io.github.testotter.spi.lang.TestRunResult;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * A language adapter for a toy language, to exercise {@code LanguageAdapterContract}: every line
 * {@code test NAME BODY} of a {@code .toy} file is a test, {@code #} starts a comment and
 * whitespace is insignificant. A body token {@code @ID} names the test's clause. {@code testHash}
 * covers the body, {@code fixtureHash} the other lines.
 */
// The method count is fixed by the LanguageAdapter SPI (LLD §9.1).
@SuppressWarnings("PMD.TooManyMethods")
class ToyLanguageAdapter implements LanguageAdapter {

  @Override
  public String id() {
    return "toy-language-adapter";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public SubjectModel describeSubject(final Spec spec, final ProjectLayout layout) {
    return new SubjectModel("", "sha256:0", List.of());
  }

  @Override
  public SymbolLookup symbols(final ProjectLayout layout) {
    throw new UnsupportedOperationException();
  }

  @Override
  public SupportIndex indexSupport(final ProjectLayout layout) {
    return new SupportIndex("", "sha256:0", List.of());
  }

  @Override
  public TestDiscovery discoverTests(final ProjectLayout layout) {
    final List<DiscoveredTest> tests = new ArrayList<>();
    layout.managedTestSources().forEach(root -> discover(root.resolve("tests.toy"), true, tests));
    layout
        .handWrittenTestSources()
        .forEach(root -> discover(root.resolve("tests.toy"), false, tests));
    return new TestDiscovery(tests, List.of());
  }

  private static void discover(
      final Path file, final boolean managed, final List<DiscoveredTest> tests) {
    final List<String> lines = lines(file);
    for (int i = 0; i < lines.size(); i++) {
      final String line = normalized(lines.get(i));
      if (line.startsWith("test ")) {
        tests.add(
            new DiscoveredTest(
                file.getParent().getFileName() + "#" + line.split(" ", -1)[1],
                file,
                new SourceRange(i + 1, i + 1),
                managed,
                clause(line),
                Optional.empty(),
                Optional.empty(),
                Optional.empty()));
      }
    }
  }

  @Override
  public String testHash(final DiscoveredTest test) {
    return Integer.toHexString(
        normalized(lines(test.file()).get(test.range().startLine() - 1)).hashCode());
  }

  private static Optional<ClauseId> clause(final String line) {
    return Arrays.stream(line.split(" ", -1))
        .filter(token -> token.startsWith("@"))
        .map(token -> new ClauseId(token.substring(1)))
        .findFirst();
  }

  @Override
  public String renameClause(final DiscoveredTest test, final ClauseId newId) {
    final List<String> lines = new ArrayList<>(lines(test.file()));
    final int index = test.range().startLine() - 1;
    lines.set(
        index,
        lines.get(index).replace("@" + test.clause().orElseThrow().value(), "@" + newId.value()));
    return String.join("\n", lines) + "\n";
  }

  @Override
  public String fixtureHash(final Path testClassFile) {
    return Integer.toHexString(
        lines(testClassFile).stream()
            .map(ToyLanguageAdapter::normalized)
            .filter(line -> !line.startsWith("test "))
            .collect(Collectors.joining("\n"))
            .hashCode());
  }

  /** Drops comments and collapses whitespace. */
  static String normalized(final String line) {
    final int comment = line.indexOf('#');
    return (comment < 0 ? line : line.substring(0, comment)).strip().replaceAll("\\s+", " ");
  }

  static List<String> lines(final Path file) {
    try {
      return Files.readAllLines(file, StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  @Override
  public GeneratedFilePlan planFile(final Spec spec) {
    return new GeneratedFilePlan(Path.of("tests.toy"), "tests");
  }

  @Override
  public List<GuardrailRule> guardrailRules() {
    return List.of();
  }

  @Override
  public CompileResult compile(final List<GeneratedFile> files, final ProjectLayout layout) {
    return new CompileResult(List.of());
  }

  @Override
  public TestRunResult run(
      final List<String> testIds, final ProjectLayout layout, final Duration timeout) {
    return new TestRunResult(List.of());
  }

  @Override
  public PromptTemplate promptTemplate(final Level level) {
    return new PromptTemplate("toy@1", "");
  }
}
