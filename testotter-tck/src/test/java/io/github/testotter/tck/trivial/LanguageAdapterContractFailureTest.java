package io.github.testotter.tck.trivial;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import io.github.testotter.spi.lang.DiscoveredTest;
import io.github.testotter.spi.lang.LanguageAdapter;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.tck.LanguageAdapterContract;
import io.github.testotter.tck.SourceEdit;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link LanguageAdapterContract} fails adapters whose hashes are unstable or blind. */
// These tests call the contract checks directly to prove that each one fails on a broken adapter.
@SuppressWarnings("JUnitMethodInvoked")
class LanguageAdapterContractFailureTest {

  /** Hashes raw lines, so formatting changes the hashes. */
  private static final class RawHashes extends ToyLanguageAdapter {
    @Override
    public String testHash(final DiscoveredTest test) {
      return ToyFiles.lines(test.file()).get(test.range().startLine() - 1);
    }
  }

  /** Never changes a hash. */
  private static final class ConstantHashes extends ToyLanguageAdapter {
    @Override
    public String testHash(final DiscoveredTest test) {
      return "0";
    }

    @Override
    public String fixtureHash(final Path testClassFile) {
      return "0";
    }
  }

  /** Renames nothing. */
  private static final class NoRename extends ToyLanguageAdapter {
    @Override
    public String renameClause(final DiscoveredTest test, final ClauseId newId) {
      return String.join("\n", ToyFiles.lines(test.file())) + "\n";
    }
  }

  /** Returns a guardrail rule whose violation counts the checks. */
  private static final class CountingRules extends ToyLanguageAdapter {
    private final AtomicInteger checks = new AtomicInteger();

    @Override
    public List<GuardrailRule> guardrailRules() {
      return List.of(
          new ConfigurableRule("X-TEST-001", Set.of(Level.UNIT), List.of()) {
            @Override
            public List<GuardrailViolation> check(
                final GeneratedFileView file,
                final ClauseView clause,
                final EffectiveSteeringView steering) {
              return List.of(
                  new GuardrailViolation(
                      "X-TEST-001", "check " + checks.incrementAndGet(), Optional.empty()));
            }
          });
    }
  }

  /** Runs the toy fixture and edits against another adapter. */
  private static LanguageAdapterContract contract(
      final LanguageAdapter adapter, final List<SourceEdit> edits) {
    return new LanguageAdapterContract() {
      @Override
      protected LanguageAdapter extension() {
        return adapter;
      }

      @Override
      protected ProjectLayout fixtureProject(final Path project) throws IOException {
        return ToyLanguageAdapterTest.toyProject(project);
      }

      @Override
      protected List<String> fixtureTestIds() {
        return List.of("tests#refund");
      }

      @Override
      protected List<SourceEdit> formattingEdits() {
        return edits;
      }

      @Override
      protected List<SourceEdit> testEdits() {
        return edits;
      }

      @Override
      protected List<SourceEdit> fixtureEdits() {
        return edits;
      }
    };
  }

  @TempDir private Path dir;

  @Test
  void nonDeterministicGuardrailRulesFail() {
    final CountingRules adapter = new CountingRules();

    assertThatThrownBy(contract(adapter, List.of())::guardrailRulesAreDeterministic)
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("guardrail checks");
  }

  @Test
  void unexpectedTestIdsFail() {
    assertThatThrownBy(
            () -> contract(new ToyLanguageAdapter(), List.of()).discoversTheFixtureTests(dir))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void hashesThatSeeFormattingFail() {
    final LanguageAdapterContract contract =
        contract(
            new RawHashes(),
            List.of(SourceEdit.of(ToyLanguageAdapterTest.FILE, "refund   ", "refund ")));

    assertThatThrownBy(() -> contract.formattingEditsKeepTheHashes(dir))
        .isInstanceOf(AssertionError.class)
        .hasMessageContaining("hashes after");
  }

  @Test
  void hashesThatMissTokenEditsFail() {
    final LanguageAdapterContract contract =
        contract(
            new ConstantHashes(),
            List.of(
                new SourceEdit(
                    ToyLanguageAdapterTest.FILE, "expect 1", "expect 9", "tests#refund")));

    assertThatThrownBy(() -> contract.testEditsChangeOnlyTheirTestHash(dir.resolve("test")))
        .hasMessageContaining("testHash after");
    assertThatThrownBy(() -> contract.fixtureEditsChangeOnlyTheFixtureHash(dir.resolve("fixture")))
        .hasMessageContaining("fixtureHash after");
  }

  @Test
  void anEditWhoseTargetIsMissingOrRepeatedFails() {
    final LanguageAdapterContract missing =
        contract(
            new ToyLanguageAdapter(),
            List.of(SourceEdit.of(ToyLanguageAdapterTest.FILE, "nope", "")));
    final LanguageAdapterContract repeated =
        contract(
            new ToyLanguageAdapter(),
            List.of(SourceEdit.of(ToyLanguageAdapterTest.FILE, "test", "")));

    assertThatThrownBy(() -> missing.formattingEditsKeepTheHashes(dir.resolve("missing")))
        .hasMessageContaining("contains nope");
    assertThatThrownBy(() -> repeated.formattingEditsKeepTheHashes(dir.resolve("repeated")))
        .hasMessageContaining("only once");
  }

  @Test
  void aRenameThatKeepsTheClauseFails() {
    assertThatThrownBy(
            () -> contract(new NoRename(), List.of()).renamingAClauseChangesOnlyItsTest(dir))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void aFixtureWithoutClausesFails() throws IOException {
    final LanguageAdapterContract contract =
        new LanguageAdapterContract() {
          @Override
          protected LanguageAdapter extension() {
            return new ToyLanguageAdapter();
          }

          @Override
          protected ProjectLayout fixtureProject(final Path project) throws IOException {
            final ProjectLayout layout = ToyLanguageAdapterTest.toyProject(project);
            Files.writeString(
                project.resolve(ToyLanguageAdapterTest.FILE), "test a expect 1\n", UTF_8);
            return layout;
          }

          @Override
          protected List<String> fixtureTestIds() {
            return List.of();
          }

          @Override
          protected List<SourceEdit> formattingEdits() {
            return List.of();
          }

          @Override
          protected List<SourceEdit> testEdits() {
            return List.of();
          }

          @Override
          protected List<SourceEdit> fixtureEdits() {
            return List.of();
          }
        };

    assertThatThrownBy(() -> contract.renamingAClauseChangesOnlyItsTest(dir))
        .isInstanceOf(AssertionError.class)
        .hasMessage("no managed fixture test claims a clause");
  }

  @Test
  void editsNeedATarget() {
    assertThatThrownBy(() -> SourceEdit.of("a", "", "b"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
