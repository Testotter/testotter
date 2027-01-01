package io.github.testotter.lang.java;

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

/**
 * The Java language adapter (LLD §9), registered for {@code ServiceLoader}. Methods of later tasks
 * throw {@link UnsupportedOperationException} until they are implemented.
 */
// One method per SPI capability (LLD §9.1); the coupling is that of the SPI's own value types.
@SuppressWarnings({"PMD.TooManyMethods", "PMD.CouplingBetweenObjects"})
public final class JavaLanguageAdapter implements LanguageAdapter {

  /** Creates the adapter; {@code ServiceLoader} calls this constructor. */
  public JavaLanguageAdapter() {
    // Stateless.
  }

  @Override
  public String id() {
    return "java";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  /**
   * {@inheritDoc}
   *
   * <p>Unit level: the subject class from the main sources as canonical text (LLD §9.4), or its
   * full source with {@code contextBodies: true}. Integration level: the canonical text of the
   * driver, then of each probe in spec order, from the support index (LLD §8, §10.2).
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-301} if the subject, driver or
   *     a probe is missing or not found, {@code TOE-302} if a source cannot be parsed
   */
  @Override
  public SubjectModel describeSubject(final Spec spec, final ProjectLayout layout) {
    if (spec.level() == Level.INTEGRATION) {
      return SupportCode.scan(layout).integrationSubject(spec);
    }
    return SubjectPrinter.unitSubject(spec, layout);
  }

  /** A file relative to the project directory (LLD §9.1). */
  static Path relative(final Path projectDir, final Path file) {
    return projectDir.toAbsolutePath().normalize().relativize(file.toAbsolutePath().normalize());
  }

  @Override
  public SymbolLookup symbols(final ProjectLayout layout) {
    return new JavaSymbols(layout);
  }

  @Override
  public PromptTemplate promptTemplate(final Level level) {
    return PromptTemplates.load(level);
  }

  /**
   * {@inheritDoc}
   *
   * <p>Annotated support types and the public static methods of {@code .support} packages, as
   * canonical text (LLD §10.2).
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-302} if a support source cannot
   *     be read or parsed, or a driver or probe name is not a string literal
   */
  @Override
  public SupportIndex indexSupport(final ProjectLayout layout) {
    return SupportCode.scan(layout).index();
  }

  /**
   * {@inheritDoc}
   *
   * <p>Parses every {@code .java} file of the managed, then the hand-written test source roots (LLD
   * §9.2). {@code TOL020} problems of {@code @TestotterExempt} and {@code @TestotterPending} are
   * returned, not thrown.
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-302} if a test source cannot be
   *     read or parsed, or a {@code @TestotterSpec} or {@code @TestotterClause} value is not a
   *     string literal or a valid clause ID
   */
  @Override
  public TestDiscovery discoverTests(final ProjectLayout layout) {
    return TestDiscoverer.discover(layout);
  }

  /**
   * {@inheritDoc}
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-302} if the source cannot be
   *     read or parsed, or the method is no longer at the discovered line
   */
  @Override
  public String testHash(final DiscoveredTest test) {
    return new TestHasher().testHash(test);
  }

  /**
   * {@inheritDoc}
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-302} if the source cannot be
   *     read or parsed, the method is no longer at the discovered line, or it has no
   *     {@code @TestotterClause} string literal
   */
  @Override
  public String renameClause(final DiscoveredTest test, final ClauseId newId) {
    return ClauseRenamer.rename(test, newId);
  }

  /**
   * {@inheritDoc}
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-302} if the source cannot be
   *     read or parsed
   */
  @Override
  public String fixtureHash(final Path testClassFile) {
    return new TestHasher().fixtureHash(testClassFile);
  }

  /**
   * {@inheritDoc}
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-301} for a unit spec without
   *     {@code subject}, {@code TOE-303} for an integration spec without {@code testClass} whose
   *     class cannot be named (LLD §9.1)
   */
  @Override
  public GeneratedFilePlan planFile(final Spec spec, final FilePlanSettings settings) {
    return FilePlans.plan(spec, settings);
  }

  @Override
  public Map<ClauseId, String> testMethodNames(final Spec spec) {
    return MethodNames.of(spec);
  }

  @Override
  public List<GuardrailRule> guardrailRules() {
    return io.github.testotter.lang.java.guardrail.JavaGuardrails.rules();
  }

  /**
   * {@inheritDoc}
   *
   * <p>Compiles the files with the support sources in process into {@link
   * ProjectLayout#outputDir()}, which is emptied first (LLD §9.5).
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-920} without a system Java
   *     compiler, {@code TOE-922} if the output directory cannot be cleaned or written
   */
  @Override
  public CompileResult compile(final List<GeneratedFile> files, final ProjectLayout layout) {
    return SourceCompiler.system().compile(files, layout);
  }

  /**
   * {@inheritDoc}
   *
   * <p>Runs the tests with the JUnit Platform of the test runtime class path over the classes of
   * the last {@link #compile}, in a class loader that is closed afterwards (LLD §9.5).
   *
   * @throws io.github.testotter.model.TestotterException {@code TOE-921} if the JUnit Platform
   *     cannot be loaded or fails
   */
  @Override
  public TestRunResult run(
      final List<String> testIds, final ProjectLayout layout, final Duration timeout) {
    return new TestRunner(loader -> {}).run(testIds, layout, timeout);
  }

  @Override
  public MergeResult merge(final MergeRequest request) {
    return new ClassMerger(new JavaFormatter()).merge(request);
  }

  static String sha256(final String text) {
    return Sha256.of(text);
  }
}
