package io.github.testotter.core.hash;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.model.Clause;
import io.github.testotter.model.Spec;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

/** {@code inputsHash} and its pending and template components (LLD §8, §5.5, §11.1, T2.4). */
class InputsHashTest {

  private static final List<String> BASE =
      List.of("sha256:steering", "sha256:subject", "sha256:support", "junit-unit@1", "");
  private static final String MARKER = "<!-- testotter:pending ticket=PAY-2 until=2027-02-01 -->\n";
  private static final String FRONT_MATTER_PENDING =
      "pending: { ticket: PAY-1, until: 2027-01-31 }\n";

  private static String hash(final List<String> parts) {
    return InputsHash.of(parts.get(0), parts.get(1), parts.get(2), parts.get(3), parts.get(4));
  }

  private static Spec spec(final String frontMatter, final String clauseExtra) {
    final String text =
        "---\ntestotter: 1\nlevel: unit\nsubject: com.acme.Refunds\n"
            + frontMatter
            + "---\n## REFUND-001 Refund\nThen it works\n"
            + clauseExtra;
    return SpecParser.parse(
            new SpecFile(
                "specs/refund.md",
                Path.of("specs/refund.md"),
                text,
                FrontMatterParser.parse(text).orElseThrow()))
        .spec()
        .orElseThrow();
  }

  /** The {@code inputsHash} of the spec's clause, with fixed other components. */
  private static String inputsHash(final Spec spec, final boolean pendingEnabled) {
    final Clause clause = spec.clauses().get(0);
    return InputsHash.of(
        "sha256:steering",
        "sha256:subject",
        "sha256:support",
        "junit-unit@1",
        InputsHash.pendingFlag(spec, clause, pendingEnabled));
  }

  @Test
  void hashesTheComponentsJoinedWithLineBreaks() {
    assertThat(hash(BASE))
        .isEqualTo(
            Hashes.sha256("sha256:steering\nsha256:subject\nsha256:support\njunit-unit@1\n"));
  }

  @Test
  void changesWhenAnyComponentChanges() {
    final String base = hash(BASE);

    assertThat(
            IntStream.range(0, BASE.size())
                .mapToObj(i -> {
                  final List<String> changed = new java.util.ArrayList<>(BASE);
                  changed.set(i, changed.get(i) + "x");
                  return hash(changed);
                }))
        .doesNotContain(base)
        .doesNotHaveDuplicates();
  }

  @Test
  void aClausePendingMarkerCountsOnlyWhilePendingIsEnabled() {
    final Spec plain = spec("", "");
    final Spec marked = spec("", MARKER);

    assertThat(inputsHash(marked, true)).isNotEqualTo(inputsHash(plain, true));
    assertThat(inputsHash(marked, false)).isEqualTo(inputsHash(plain, false));
  }

  @Test
  void aFrontMatterPendingCountsOnlyWhilePendingIsEnabled() {
    final Spec plain = spec("", "");
    final Spec pending = spec(FRONT_MATTER_PENDING, "");

    assertThat(inputsHash(pending, true)).isNotEqualTo(inputsHash(plain, true));
    assertThat(inputsHash(pending, false)).isEqualTo(inputsHash(plain, false));
  }

  @Test
  void togglingPendingChangesOnlyEffectivelyPendingClauses() {
    final Spec plain = spec("", "");
    final Spec pending = spec(FRONT_MATTER_PENDING, MARKER);

    assertThat(inputsHash(plain, true)).isEqualTo(inputsHash(plain, false));
    assertThat(inputsHash(pending, true)).isNotEqualTo(inputsHash(pending, false));
  }

  @Test
  void theClauseMarkerWinsOverTheFrontMatter() {
    final Spec spec = spec(FRONT_MATTER_PENDING, MARKER);

    assertThat(InputsHash.effectivePending(spec, spec.clauses().get(0)))
        .hasValueSatisfying(pending -> assertThat(pending.ticket()).isEqualTo("PAY-2"));
    final Spec frontMatterOnly = spec(FRONT_MATTER_PENDING, "");
    assertThat(InputsHash.effectivePending(frontMatterOnly, frontMatterOnly.clauses().get(0)))
        .hasValueSatisfying(pending -> assertThat(pending.ticket()).isEqualTo("PAY-1"));
    assertThat(InputsHash.pendingFlag(spec, spec.clauses().get(0), true)).isEqualTo("pending");
  }

  @Test
  void manualEntriesIgnoreTheTemplate() {
    assertThat(InputsHash.templateId(true, "junit-unit@2")).isEmpty();
    assertThat(InputsHash.templateId(false, "junit-unit@2")).isEqualTo("junit-unit@2");
  }
}
