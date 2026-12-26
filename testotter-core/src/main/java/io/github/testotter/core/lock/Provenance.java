package io.github.testotter.core.lock;

import java.time.Instant;
import java.util.Objects;

/**
 * How a locked test was produced (LLD §11.1).
 *
 * @param agent the agent adapter ID, {@code manual} for tests locked by hand
 * @param model the model name, empty if not applicable
 * @param templateId the prompt template {@code <name>@<n>}, empty for manual entries
 * @param steeringHash the {@code steeringHash} at generation
 * @param subjectHash the {@code subjectHash} at generation
 * @param supportHash the {@code supportHash} at generation
 * @param contextBodies whether method bodies were in the agent context
 * @param generatedAt when the entry was written
 * @param testotterVersion the Testotter version that wrote the entry
 */
public record Provenance(
    String agent,
    String model,
    String templateId,
    String steeringHash,
    String subjectHash,
    String supportHash,
    boolean contextBodies,
    Instant generatedAt,
    String testotterVersion) {

  /** The {@code agent} of entries created by {@code lock} from hand-written tests. */
  public static final String MANUAL = "manual";

  /** Rejects missing components. */
  public Provenance {
    Objects.requireNonNull(agent, "agent");
    Objects.requireNonNull(model, "model");
    Objects.requireNonNull(templateId, "templateId");
    Objects.requireNonNull(steeringHash, "steeringHash");
    Objects.requireNonNull(subjectHash, "subjectHash");
    Objects.requireNonNull(supportHash, "supportHash");
    Objects.requireNonNull(generatedAt, "generatedAt");
    Objects.requireNonNull(testotterVersion, "testotterVersion");
  }

  /**
   * Tells whether the entry was locked by hand.
   *
   * @return {@code true} if {@code agent} is {@link #MANUAL}
   */
  public boolean isManual() {
    return MANUAL.equals(agent);
  }
}
