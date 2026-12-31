package io.github.testotter.tck.trivial;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.lang.CompileResult;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.FilePlanSettings;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.GeneratedFilePlan;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.MergeRequest;
import io.github.testotter.spi.lang.MergeResult;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.PromptTemplate;
import io.github.testotter.spi.lang.SubjectModel;
import io.github.testotter.spi.lang.SupportIndex;
import io.github.testotter.spi.lang.SymbolLookup;
import io.github.testotter.spi.lang.TestDiscovery;
import io.github.testotter.spi.lang.TestRunResult;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * A language adapter for a toy language, to exercise {@code LanguageAdapterContract}: every line
 * {@code test NAME BODY} of a {@code .toy} file is a test, {@code #} starts a comment and
 * whitespace is insignificant. A body token {@code @ID} names the test's clause. {@code testHash}
 * covers the body, {@code fixtureHash} the other lines.
 */
// The method count and the coupling are fixed by the LanguageAdapter SPI and its value types (LLD
// §9.1).
@SuppressWarnings({"PMD.TooManyMethods", "PMD.CouplingBetweenObjects"})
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
    return new SubjectModel("", "sha256:0", List.of(), List.of());
  }

  @Override
  public SymbolLookup symbols(final ProjectLayout layout) {
    throw new UnsupportedOperationException();
  }

  @Override
  public SupportIndex indexSupport(final ProjectLayout layout) {
    return new SupportIndex("", "sha256:0", List.of(), List.of());
  }

  @Override
  public TestDiscovery discoverTests(final ProjectLayout layout) {
    return ToyFiles.discoverTests(layout);
  }

  @Override
  public String testHash(final DiscoveredTest test) {
    return Integer.toHexString(
        ToyFiles.normalized(ToyFiles.lines(test.file()).get(test.range().startLine() - 1))
            .hashCode());
  }

  @Override
  public String renameClause(final DiscoveredTest test, final ClauseId newId) {
    return ToyFiles.renameClause(test, newId);
  }

  @Override
  public String fixtureHash(final Path testClassFile) {
    return Integer.toHexString(
        ToyFiles.lines(testClassFile).stream()
            .map(ToyFiles::normalized)
            .filter(line -> !line.startsWith("test "))
            .collect(Collectors.joining("\n"))
            .hashCode());
  }

  @Override
  public GeneratedFilePlan planFile(final Spec spec, final FilePlanSettings settings) {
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
  public MergeResult merge(final MergeRequest request) {
    return new MergeResult(request.generated().or(request::existing), false, Map.of(), List.of());
  }

  @Override
  public PromptTemplate promptTemplate(final Level level) {
    return new PromptTemplate("toy@1", "");
  }
}
