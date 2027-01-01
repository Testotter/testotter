package io.github.testotter.spi.lang;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.guardrail.GuardrailRule;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Adapter for one language and test framework, for example Java + JUnit Jupiter (LLD §9.1).
 * Selected by {@code language} in {@code testotter.yaml}.
 */
// One interface per language by design (LLD §9.1): each method is a distinct adapter capability.
@SuppressWarnings("PMD.TooManyMethods")
public interface LanguageAdapter extends TestotterExtension {

  /**
   * Describes the subject (unit) or driver and probes (integration) of a spec: signatures and
   * documentation, without method bodies unless the spec opts in (LLD §9.4, D9).
   *
   * @param spec the spec
   * @param layout the project layout
   * @return the canonical subject text and its hash
   */
  SubjectModel describeSubject(Spec spec, ProjectLayout layout);

  /**
   * Returns the symbol lookup lint uses for TOL005 and TOL006 (LLD §6).
   *
   * @param layout the project layout
   * @return a lookup over the main sources, the compile class path and the support code
   */
  SymbolLookup symbols(ProjectLayout layout);

  /**
   * Indexes the developer-owned support code (LLD §10.2).
   *
   * @param layout the project layout
   * @return the canonical support index and its hash
   */
  SupportIndex indexSupport(ProjectLayout layout);

  /**
   * Discovers managed and hand-written tests (LLD §9.2).
   *
   * @param layout the project layout
   * @return every discovered test method and the problems in its Testotter annotations
   */
  TestDiscovery discoverTests(ProjectLayout layout);

  /**
   * Hashes one test method over its normalized syntax tree (LLD §9.3).
   *
   * @param test the test
   * @return the {@code testHash}, formatted {@code sha256:<hex>}
   */
  String testHash(DiscoveredTest test);

  /**
   * Rewrites the clause ID of a managed test for a clause rename (LLD §12.5): the clause
   * annotation's value and, where the language has one, the ID prefix of the display name. Nothing
   * else in the file changes, so formatting and comments survive.
   *
   * @param test the test, as discovered, claiming the old ID
   * @param newId the new clause ID
   * @return the new text of the test's file
   */
  String renameClause(DiscoveredTest test, ClauseId newId);

  /**
   * Hashes the shared fixture code of a managed test class: everything except its clause methods
   * (LLD §9.3).
   *
   * @param testClassFile the managed test class source file
   * @return the {@code fixtureHash}, formatted {@code sha256:<hex>}
   */
  String fixtureHash(Path testClassFile);

  /**
   * Plans the managed test file of a spec (LLD §9.1): front matter {@code testClass}, else a name
   * derived from the spec, such as the subject's for a unit spec, or {@code
   * generate.integrationPackage} and the spec's path for an integration spec.
   *
   * @param spec the spec
   * @param settings the spec roots and {@code generate.integrationPackage}
   * @return the target path and class name
   */
  GeneratedFilePlan planFile(Spec spec, FilePlanSettings settings);

  /**
   * Returns the test method name of each clause of a spec (LLD §9.1, T10.10), derived from the
   * clause and valid in the adapter's language, such as {@code fullRefund} for {@code ## REFUND-001
   * Full refund}. The prompt names the method and the response parser rejects another one; two
   * clauses with the same name are lint error TOL016 and stop generation ({@code TOE-909}).
   *
   * <p>The default returns no names: the agent chooses each method name, as before 0.3.
   *
   * @param spec the spec
   * @return the method name by clause ID, for every clause of the spec, or an empty map
   */
  default Map<ClauseId, String> testMethodNames(final Spec spec) {
    return Map.of();
  }

  /**
   * Returns the adapter's built-in guardrail rules (LLD §9.1, §10.4: G001 to G012 for Java).
   *
   * @return the guardrail rules; the orchestrator runs them together with extension rules
   */
  List<GuardrailRule> guardrailRules();

  /**
   * Compiles generated files with the support sources (LLD §9.5; generation only).
   *
   * @param files the generated files
   * @param layout the project layout
   * @return the compile errors, empty on success
   */
  CompileResult compile(List<GeneratedFile> files, ProjectLayout layout);

  /**
   * Runs tests in process (LLD §9.5; generation only).
   *
   * @param testIds the test IDs, such as {@code com.acme.FooSpecTest#bar}
   * @param layout the project layout
   * @param timeout the default timeout of each test ({@code generate.maxTimeoutSeconds}); a test
   *     that runs longer fails
   * @return one outcome per test
   */
  TestRunResult run(List<String> testIds, ProjectLayout layout, Duration timeout);

  /**
   * Merges generated test methods into a managed test class and formats it (LLD §10.6; generation
   * only). Clause methods that are not targets keep their text; the other members are taken from
   * the generated class only if the agent changed them.
   *
   * @param request the existing and the generated class and the edits
   * @return the merged class, or the problems that the agent must fix
   * @throws io.github.testotter.model.TestotterException {@code TOE-907} if the formatter cannot
   *     run; {@code TOE-302} if the existing class does not parse
   */
  MergeResult merge(MergeRequest request);

  /**
   * Returns the current prompt template for a level (LLD §9.1, §10.3, O5).
   *
   * @param level the test level
   * @return the template; verify reads only its ID
   */
  PromptTemplate promptTemplate(Level level);
}
