package io.github.testotter.core.project;

import io.github.testotter.core.hash.InputsHash;

/**
 * The current hashes of one clause (LLD §8): its {@code clauseHash} and the components of its
 * {@code inputsHash}.
 *
 * @param clauseHash the clause hash
 * @param steeringHash the effective steering hash
 * @param subjectHash the subject hash
 * @param supportHash the support index hash
 * @param templateId the adapter's current prompt template ID
 * @param pendingFlag the pending component
 */
public record ClauseInputs(
    String clauseHash,
    String steeringHash,
    String subjectHash,
    String supportHash,
    String templateId,
    String pendingFlag) {

  /** The {@code inputsHash} of a generated entry, or of a manual one with an empty template. */
  public String inputsHash(final boolean manual) {
    return InputsHash.of(
        steeringHash,
        subjectHash,
        supportHash,
        InputsHash.templateId(manual, templateId),
        pendingFlag);
  }
}
