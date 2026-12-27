package io.github.testotter.lang.java;

import io.github.testotter.model.ClauseId;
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
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;

/**
 * The Java language adapter (LLD §9), registered for {@code ServiceLoader}. Methods of later tasks
 * throw {@link UnsupportedOperationException} until they are implemented.
 */
// One method per SPI capability (LLD §9.1).
@SuppressWarnings("PMD.TooManyMethods")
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
      return integrationSubject(spec, SupportCode.scan(layout));
    }
    final String subject =
        spec.subject()
            .orElseThrow(() -> JavaErrors.subjectNotFound(spec.path() + " has no 'subject'"));
    final JavaSources.Located located =
        JavaSources.find(layout.mainSources(), subject)
            .orElseThrow(() ->
                JavaErrors.subjectNotFound(
                    "subject " + subject + " of " + spec.path() + " is not in the main sources"));
    final String text =
        spec.contextBodies()
            ? located.text()
            : new SubjectPrinter().print(located.unit(), located.type());
    return new SubjectModel(text, sha256(text));
  }

  private static SubjectModel integrationSubject(final Spec spec, final SupportCode support) {
    final String driver =
        spec.driver()
            .orElseThrow(() -> JavaErrors.driverNotFound(spec.path() + " has no 'driver'"));
    final StringBuilder text =
        new StringBuilder(
            support
                .driver(driver)
                .orElseThrow(() ->
                    JavaErrors.driverNotFound(
                        "driver "
                            + driver
                            + " of "
                            + spec.path()
                            + " is not in the support sources")));
    for (final String probe : spec.probes()) {
      text.append('\n')
          .append(
              support
                  .probe(probe)
                  .orElseThrow(() ->
                      JavaErrors.driverNotFound(
                          "probe "
                              + probe
                              + " of "
                              + spec.path()
                              + " is not in the support sources")));
    }
    return new SubjectModel(text.toString(), sha256(text.toString()));
  }

  @Override
  public SymbolLookup symbols(final ProjectLayout layout) {
    return new JavaSymbols(layout);
  }

  @Override
  public PromptTemplate promptTemplate(final Level level) {
    final String id = "junit-" + level.name().toLowerCase(Locale.ROOT) + "@1";
    try (InputStream in =
        JavaLanguageAdapter.class.getResourceAsStream("templates/" + id + ".md")) {
      return new PromptTemplate(id, new String(in.readAllBytes(), StandardCharsets.UTF_8));
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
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

  @Override
  public GeneratedFilePlan planFile(final Spec spec) {
    throw notYet("T9.1");
  }

  @Override
  public List<GuardrailRule> guardrailRules() {
    throw notYet("T9.4");
  }

  @Override
  public CompileResult compile(final List<GeneratedFile> files, final ProjectLayout layout) {
    throw notYet("T9.5");
  }

  @Override
  public TestRunResult run(final List<String> testIds, final ProjectLayout layout) {
    throw notYet("T9.5");
  }

  private static UnsupportedOperationException notYet(final String task) {
    return new UnsupportedOperationException("not implemented yet (" + task + ")");
  }

  static String sha256(final String text) {
    try {
      return "sha256:"
          + HexFormat.of()
              .formatHex(
                  MessageDigest.getInstance("SHA-256")
                      .digest(text.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      // Every Java platform must support SHA-256 (MessageDigest specification).
      throw new IllegalStateException(e);
    }
  }
}
