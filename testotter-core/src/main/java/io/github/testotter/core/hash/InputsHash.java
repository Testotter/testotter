package io.github.testotter.core.hash;

import io.github.testotter.model.Clause;
import io.github.testotter.model.Pending;
import io.github.testotter.model.Spec;
import java.util.Optional;

/**
 * {@code inputsHash}: everything besides the clause text that would change a generated test (LLD
 * §8).
 */
public final class InputsHash {

  /** The pending component of an effectively pending clause while pending is enabled. */
  public static final String PENDING = "pending";

  private InputsHash() {}

  /**
   * Computes {@code inputsHash}.
   *
   * @param steeringHash the clause's {@code steeringHash}
   * @param subjectHash the spec's {@code subjectHash}
   * @param supportHash the module's {@code supportHash}
   * @param templateId the prompt template ID; empty for manual lock entries (LLD §11.1)
   * @param pendingFlag {@link #PENDING} or empty, see {@link #pendingFlag}
   * @return {@code sha256:<hex>} of the components joined with {@code \n}
   */
  public static String of(
      final String steeringHash,
      final String subjectHash,
      final String supportHash,
      final String templateId,
      final String pendingFlag) {
    return Hashes.sha256(
        String.join("\n", steeringHash, subjectHash, supportHash, templateId, pendingFlag));
  }

  /**
   * Returns the effective pending of a clause: its own marker, else the spec's front matter (LLD
   * §5.5).
   *
   * @param spec the clause's spec
   * @param clause the clause
   * @return the effective pending, if any
   */
  public static Optional<Pending> effectivePending(final Spec spec, final Clause clause) {
    return clause.pending().or(spec::pending);
  }

  /**
   * Returns the pending component of {@code inputsHash}.
   *
   * @param spec the clause's spec
   * @param clause the clause
   * @param pendingEnabled {@code verify.pending.enabled}
   * @return {@link #PENDING} if the clause is effectively pending and pending is enabled, else
   *     empty
   */
  public static String pendingFlag(
      final Spec spec, final Clause clause, final boolean pendingEnabled) {
    return pendingEnabled && effectivePending(spec, clause).isPresent() ? PENDING : "";
  }

  /**
   * Returns the template component of {@code inputsHash} for a locked clause.
   *
   * @param manualEntry whether the lock entry was created by {@code lock} (agent {@code manual})
   * @param currentTemplateId the adapter's current template ID for the level
   * @return empty for manual entries, so template upgrades do not affect them; else the current ID
   */
  public static String templateId(final boolean manualEntry, final String currentTemplateId) {
    return manualEntry ? "" : currentTemplateId;
  }
}
