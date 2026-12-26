package io.github.testotter.core.verify;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import java.util.Map;
import java.util.Objects;

/**
 * A spec with the current hashes of its clauses, computed by the caller (LLD §8, §12.1).
 *
 * @param spec the parsed spec
 * @param clauseHashes the current clause hash of every clause (LLD §5.4)
 * @param inputsHashes the current inputs hash of every clause; for a manual lock entry it is
 *     computed with an empty template ID ({@code InputsHash.templateId})
 */
public record CurrentSpec(
    Spec spec, Map<ClauseId, String> clauseHashes, Map<ClauseId, String> inputsHashes) {
  /** Rejects missing components and copies the maps. */
  public CurrentSpec {
    Objects.requireNonNull(spec, "spec");
    clauseHashes = Map.copyOf(clauseHashes);
    inputsHashes = Map.copyOf(inputsHashes);
  }

  /**
   * Returns the spec path as used by locks and {@code @TestotterSpec}.
   *
   * @return the repo-relative path with {@code /} separators
   */
  public String path() {
    return spec.path().toString().replace('\\', '/');
  }
}
