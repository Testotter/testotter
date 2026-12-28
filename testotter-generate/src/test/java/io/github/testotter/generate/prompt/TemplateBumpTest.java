package io.github.testotter.generate.prompt;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.hash.InputsHash;
import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.CurrentSpec;
import io.github.testotter.core.verify.Verifier;
import io.github.testotter.core.verify.VerifyInput;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.generate.Fixtures;
import io.github.testotter.lang.java.JavaLanguageAdapter;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Level;
import io.github.testotter.model.SourceRange;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.DiscoveredTest;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Bumping the template ID makes generated lock entries {@code INPUTS_CHANGED} and leaves manual
 * ones {@code IN_SYNC} (LLD O5, §8): the template ID is part of {@code inputsHash}, empty for
 * manual entries.
 */
class TemplateBumpTest {

  private static final String CLASS = "com.acme.RefundSpecTest";

  @TempDir private Path dir;

  private static String inputs(final String templateId) {
    return InputsHash.of("sha256:steering", "sha256:subject", "sha256:support", templateId, "");
  }

  private static LockEntry entry(final String agent, final String templateId, final String test) {
    return new LockEntry(
        "sha256:clause",
        inputs(templateId),
        test,
        "sha256:" + test,
        List.of(2),
        List.of(),
        new Provenance(agent, "", templateId, "s", "s", "s", false, Instant.EPOCH, "0.2.0"),
        Optional.empty());
  }

  private List<ClauseVerdict> verify(final String currentTemplateId) {
    Fixtures.refunds(dir);
    final Spec spec = Fixtures.refundSpec(dir);
    final Map<ClauseId, LockEntry> entries = new LinkedHashMap<>();
    entries.put(new ClauseId("REFUND-001"), entry("scripted", "junit-unit@1", CLASS + "#one"));
    entries.put(new ClauseId("REFUND-002"), entry("manual", "", CLASS + "#two"));
    final Map<ClauseId, String> clauseHashes = new HashMap<>();
    final Map<ClauseId, String> inputsHashes = new HashMap<>();
    final List<DiscoveredTest> tests = new ArrayList<>();
    final Map<String, String> testHashes = new HashMap<>();
    final Path file = dir.resolve(Fixtures.MANAGED_CLASS);
    for (final Clause clause : spec.clauses()) {
      final LockEntry entry = entries.get(clause.id());
      clauseHashes.put(clause.id(), "sha256:clause");
      inputsHashes.put(
          clause.id(),
          inputs(InputsHash.templateId(entry.provenance().isManual(), currentTemplateId)));
      tests.add(
          new DiscoveredTest(
              entry.test(),
              file,
              new SourceRange(1, 2),
              true,
              Optional.of(clause.id()),
              Optional.of("specs/refund.md"),
              Optional.empty(),
              Optional.empty()));
      testHashes.put(entry.test(), entry.testHash());
    }
    return Verifier.verify(
            new VerifyInput(
                dir,
                List.of(new CurrentSpec(spec, clauseHashes, inputsHashes)),
                Map.of(
                    "specs/refund.md", LockFile.of("specs/refund.md", CLASS, "sha256:f", entries)),
                Optional.empty(),
                tests,
                testHashes,
                Map.of(file, "sha256:f"),
                List.of(),
                false))
        .clauses();
  }

  @Test
  void theCurrentTemplateKeepsEveryClauseInSync() {
    final String current = new JavaLanguageAdapter().promptTemplate(Level.UNIT).id();

    assertThat(verify(current))
        .extracting(ClauseVerdict::state)
        .containsExactly(VerifyState.IN_SYNC, VerifyState.IN_SYNC);
  }

  @Test
  void aBumpedTemplateChangesOnlyGeneratedClauses() {
    assertThat(verify("junit-unit@2"))
        .extracting(ClauseVerdict::state)
        .containsExactly(VerifyState.INPUTS_CHANGED, VerifyState.IN_SYNC);
  }
}
