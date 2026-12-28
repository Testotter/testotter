package io.github.testotter.tck;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.TestDiscovery;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Contract for a {@link LanguageAdapter} (LLD §29): besides the generic checks of {@link
 * ExtensionContract}, discovery on the adapter's fixture project, and {@code testHash} and {@code
 * fixtureHash} stability: formatting-only edits keep both, a token edit of a test method changes
 * only that test's hash, and a token edit of shared fixture code changes only the {@code
 * fixtureHash}; renaming a clause (LLD §12.5) changes only the renamed test's hash; the built-in
 * guardrail rules give equal results on repeated checks of {@link GuardrailSample#defaults()}.
 */
// The checks are public: they are API that extension projects inherit from another package. The
// method count is the contract: one hook per fixture input and one method per check (LLD §29).
@SuppressWarnings({"PMD.JUnitJupiterTestShouldBePackagePrivate", "PMD.TooManyMethods"})
public abstract class LanguageAdapterContract extends ExtensionContract<LanguageAdapter> {

  /** The clause ID {@link #renamingAClauseChangesOnlyItsTest} renames to. */
  private static final ClauseId RENAMED = new ClauseId("RENAMED-001");

  /** Creates the contract. */
  protected LanguageAdapterContract() {
    super();
  }

  /**
   * Returns the language adapter under test.
   *
   * @return the language adapter under test
   */
  @Override
  protected abstract LanguageAdapter extension();

  /**
   * Copies the adapter's fixture project into an empty directory.
   *
   * @param dir the empty target directory
   * @return the layout of the copy
   * @throws IOException if the copy fails
   */
  protected abstract ProjectLayout fixtureProject(Path dir) throws IOException;

  /**
   * Returns the IDs that {@code discoverTests} must return for the fixture project.
   *
   * @return the test IDs, in discovery order
   */
  protected abstract List<String> fixtureTestIds();

  /**
   * Returns formatting-only edits (whitespace, comments, display names): no hash may change.
   *
   * @return the edits, each applied to a fresh copy
   */
  protected abstract List<SourceEdit> formattingEdits();

  /**
   * Returns token edits of test methods, each naming the test whose {@code testHash} changes.
   *
   * @return the edits, each applied to a fresh copy
   */
  protected abstract List<SourceEdit> testEdits();

  /**
   * Returns token edits of the shared fixture code of a managed test class (fields, lifecycle and
   * helper methods): its {@code fixtureHash} changes and no {@code testHash} does.
   *
   * @return the edits, each applied to a fresh copy
   */
  protected abstract List<SourceEdit> fixtureEdits();

  /**
   * Discovery finds the fixture tests, and finds them again in the same order.
   *
   * @param dir a temporary directory
   * @throws IOException if the fixture cannot be copied
   */
  @Test
  public void discoversTheFixtureTests(@TempDir final Path dir) throws IOException {
    final LanguageAdapter adapter = extension();
    final ProjectLayout layout = fixtureProject(dir);
    final TestDiscovery discovery = adapter.discoverTests(layout);

    assertThat(discovery.tests()).extracting(DiscoveredTest::id).isEqualTo(fixtureTestIds());
    assertThat(adapter.discoverTests(layout)).as("second discovery").isEqualTo(discovery);
  }

  /**
   * Formatting-only edits keep every {@code testHash} and {@code fixtureHash}.
   *
   * @param dir a temporary directory
   * @throws IOException if the fixture cannot be copied or edited
   */
  @Test
  public void formattingEditsKeepTheHashes(@TempDir final Path dir) throws IOException {
    checkEdits(dir, formattingEdits(), edit -> Optional.empty(), "");
  }

  /**
   * A token edit of a test method changes its {@code testHash} and no other hash.
   *
   * @param dir a temporary directory
   * @throws IOException if the fixture cannot be copied or edited
   */
  @Test
  public void testEditsChangeOnlyTheirTestHash(@TempDir final Path dir) throws IOException {
    checkEdits(dir, testEdits(), edit -> Optional.of("test:" + edit.testId()), "testHash");
  }

  /**
   * A token edit of shared fixture code changes that class's {@code fixtureHash} and no {@code
   * testHash}.
   *
   * @param dir a temporary directory
   * @throws IOException if the fixture cannot be copied or edited
   */
  @Test
  public void fixtureEditsChangeOnlyTheFixtureHash(@TempDir final Path dir) throws IOException {
    checkEdits(
        dir,
        fixtureEdits(),
        edit -> Optional.of(FixtureHashes.FIXTURE + edit.file()),
        "fixtureHash");
  }

  /**
   * Renaming the clause of the first managed fixture test that claims one (LLD §12.5) makes the
   * test claim the new ID, changes its {@code testHash} and no other hash.
   *
   * @param dir a temporary directory
   * @throws IOException if the fixture cannot be copied or the file cannot be written
   */
  @Test
  public void renamingAClauseChangesOnlyItsTest(@TempDir final Path dir) throws IOException {
    final LanguageAdapter adapter = extension();
    final ProjectLayout layout = fixtureProject(dir);
    final DiscoveredTest test =
        adapter.discoverTests(layout).tests().stream()
            .filter(candidate -> candidate.managed() && candidate.clause().isPresent())
            .findFirst()
            .orElseThrow(() -> new AssertionError("no managed fixture test claims a clause"));
    final Map<String, String> before = FixtureHashes.of(adapter, layout);

    Files.writeString(test.file(), adapter.renameClause(test, RENAMED), StandardCharsets.UTF_8);

    assertThat(adapter.discoverTests(layout).tests())
        .filteredOn(candidate -> candidate.id().equals(test.id()))
        .extracting(DiscoveredTest::clause)
        .containsExactly(Optional.of(RENAMED));
    final Map<String, String> after = FixtureHashes.of(adapter, layout);
    final String key = "test:" + test.id();
    assertThat(after.remove(key)).as("testHash after the rename").isNotEqualTo(before.remove(key));
    assertThat(after).as("other hashes after the rename").isEqualTo(before);
  }

  /**
   * Every built-in guardrail rule ({@code guardrailRules()}, LLD §10.4) gives equal results when
   * the default samples are checked twice, and on new rule instances.
   */
  @Test
  public void guardrailRulesAreDeterministic() {
    final List<List<GuardrailViolation>> expected = guardrailChecks(extension());
    assertThat(guardrailChecks(extension())).as("guardrail checks").isEqualTo(expected);
  }

  private static List<List<GuardrailViolation>> guardrailChecks(final LanguageAdapter adapter) {
    final List<GuardrailRule> rules = adapter.guardrailRules();
    final List<List<GuardrailViolation>> results = new ArrayList<>();
    for (final GuardrailSample sample : GuardrailSample.defaults()) {
      for (final GuardrailRule rule : rules) {
        results.add(rule.check(sample.file(), sample.clause(), sample.steering()));
        results.add(rule.check(sample.file(), sample.clause(), sample.steering()));
      }
    }
    return results;
  }

  /**
   * Applies each edit to a fresh copy: the hash under {@code changed} (if any) must change, every
   * other hash must stay.
   */
  private void checkEdits(
      final Path dir,
      final List<SourceEdit> edits,
      final Function<SourceEdit, Optional<String>> changed,
      final String what)
      throws IOException {
    for (int i = 0; i < edits.size(); i++) {
      final SourceEdit edit = edits.get(i);
      final Path project = dir.resolve(Integer.toString(i));
      final ProjectLayout layout = fixtureProject(project);
      final Map<String, String> before = FixtureHashes.of(extension(), layout);
      FixtureHashes.apply(project, edit);
      final Map<String, String> after = FixtureHashes.of(extension(), layout);
      final Optional<String> key = changed.apply(edit);
      if (key.isPresent()) {
        assertThat(after.remove(key.get()))
            .as("%s after %s", what, edit)
            .isNotEqualTo(before.remove(key.get()));
      }
      assertThat(after).as("other hashes after %s", edit).isEqualTo(before);
    }
  }
}
