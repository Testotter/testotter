package io.github.testotter.core.lock;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.lint.LintContext;
import io.github.testotter.core.lint.Linter;
import io.github.testotter.core.lint.SpecSet;
import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.lang.SymbolLookup;
import java.nio.file.Path;
import java.time.Instant;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The TOL007/TOL012 fixtures of T1.4 against real lock files (LLD §6, T2.3). */
class LockFileLookupTest {

  private static final String SPEC = "specs/refund.md";
  private static final String UNIT =
      "---\ntestotter: 1\nlevel: unit\nsubject: com.acme.Refunds\n---\n";

  @TempDir private Path project;

  private static LockEntry entry(final String... previousIds) {
    return new LockEntry(
        "sha256:c",
        "sha256:i",
        "com.acme.RefundsSpecTest#t",
        "sha256:t",
        List.of(),
        Arrays.stream(previousIds).map(ClauseId::new).toList(),
        new Provenance(
            "manual", "", "", "sha256:s", "sha256:s", "sha256:s", false, Instant.EPOCH, "0.1.0"),
        Optional.empty());
  }

  private List<String> lint(final String text) {
    final SymbolLookup symbols =
        new SymbolLookup() {
          @Override
          public boolean classExists(final String className) {
            return true;
          }

          @Override
          public boolean driverExists(final String name) {
            return true;
          }

          @Override
          public boolean probeExists(final String name) {
            return true;
          }

          @Override
          public boolean fixturesExists(final String name) {
            return true;
          }
        };
    final LintContext context =
        new LintContext(
            symbols,
            new LockFileLookup(new LockStore(project)),
            id -> true,
            spec -> Optional.empty());
    final SpecFile file =
        new SpecFile(
            SPEC, project.resolve(SPEC), text, FrontMatterParser.parse(text).orElseThrow());
    return new Linter(context)
        .lint(new SpecSet(List.of(SpecParser.parse(file)))).stream()
            .filter(finding -> Set.of("TOL007", "TOL012").contains(finding.ruleId()))
            .map(finding -> finding.ruleId() + ":" + finding.line())
            .toList();
  }

  @Test
  void renameSourcesInTheLockPassAndCompletedRenamesWarn() {
    new LockStore(project)
        .write(
            LockFile.of(
                SPEC,
                "com.acme.RefundsSpecTest",
                "sha256:f",
                Map.of(
                    new ClauseId("REFUND-001"), entry(),
                    new ClauseId("REFUND-009"), entry("REFUND-004"),
                    new ClauseId("REFUND-012"), entry("REFUND-002"))));

    assertThat(
            lint(
                UNIT
                    + "## REFUND-011 New\n<!-- testotter:renamed-from REFUND-001 -->\nThen a\n"
                    + "## REFUND-013 Newer\nThen b\n<!-- testotter:renamed-from REFUND-004 -->\n"
                    + "## REFUND-012 Done\nThen c\n<!-- testotter:renamed-from REFUND-002 -->\n"))
        .containsExactly("TOL012:14");
  }

  @Test
  void withoutALockFileEveryRenameSourceIsUnknown() {
    assertThat(
            lint(UNIT + "## REFUND-011 New\nThen a\n<!-- testotter:renamed-from REFUND-001 -->\n"))
        .containsExactly("TOL007:8");
  }
}
