package io.github.testotter.tck.trivial;

import io.github.testotter.model.Level;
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
import io.github.testotter.tck.LanguageAdapterContract;
import java.nio.file.Path;
import java.util.List;

/** A trivial language adapter passes {@link LanguageAdapterContract}. */
class TrivialLanguageAdapterTest extends LanguageAdapterContract {

  @Override
  protected LanguageAdapter extension() {
    return new Trivial();
  }

  // The method count is fixed by the LanguageAdapter SPI (LLD §9.1).
  @SuppressWarnings("PMD.TooManyMethods")
  private static final class Trivial implements LanguageAdapter {
    @Override
    public String id() {
      return "trivial-language-adapter";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public SubjectModel describeSubject(final Spec spec, final ProjectLayout layout) {
      return new SubjectModel("", "sha256:0");
    }

    @Override
    public SymbolLookup symbols(final ProjectLayout layout) {
      throw new UnsupportedOperationException();
    }

    @Override
    public SupportIndex indexSupport(final ProjectLayout layout) {
      return new SupportIndex("", "sha256:0");
    }

    @Override
    public TestDiscovery discoverTests(final ProjectLayout layout) {
      return new TestDiscovery(List.of(), List.of());
    }

    @Override
    public String testHash(final DiscoveredTest test) {
      return "sha256:0";
    }

    @Override
    public String fixtureHash(final Path testClassFile) {
      return "sha256:0";
    }

    @Override
    public GeneratedFilePlan planFile(final Spec spec) {
      return new GeneratedFilePlan(Path.of("Trivial.java"), "Trivial");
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
    public TestRunResult run(final List<String> testIds, final ProjectLayout layout) {
      return new TestRunResult(List.of());
    }

    @Override
    public PromptTemplate promptTemplate(final Level level) {
      return new PromptTemplate("trivial@1", "");
    }
  }
}
