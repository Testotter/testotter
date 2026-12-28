package io.github.testotter.engine;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.Provenance;
import io.github.testotter.core.project.ClauseInputs;
import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.VerifyState;
import java.util.ArrayList;
import java.util.List;

/**
 * Lists the {@code INPUTS_CHANGED} clauses by cause (LLD §16.4, Phase 1): each stored component of
 * the lock entry's provenance is compared with the current one.
 */
final class ImpactAnalysis {

  private ImpactAnalysis() {}

  static ImpactResult analyse(final ProjectSnapshot snapshot, final List<ClauseVerdict> verdicts) {
    final List<ImpactEntry> entries = new ArrayList<>();
    for (final ClauseVerdict verdict : verdicts) {
      if (verdict.state() != VerifyState.INPUTS_CHANGED) {
        continue;
      }
      // INPUTS_CHANGED needs a lock entry and a parsed spec.
      final LockEntry entry = snapshot.locks().get(verdict.spec()).clauses().get(verdict.clause());
      final ClauseInputs current =
          snapshot
              .clauseInputs(verdict.spec(), verdict.clause())
              .orElseThrow(() -> new IllegalStateException("no hashes for " + verdict.clause()));
      entries.add(
          new ImpactEntry(verdict.spec(), verdict.clause(), causes(entry.provenance(), current)));
    }
    return new ImpactResult(entries);
  }

  private static List<ImpactCause> causes(final Provenance locked, final ClauseInputs current) {
    final List<ImpactCause> causes = new ArrayList<>();
    if (!locked.steeringHash().equals(current.steeringHash())) {
      causes.add(ImpactCause.STEERING);
    }
    if (!locked.subjectHash().equals(current.subjectHash())) {
      causes.add(ImpactCause.SUBJECT);
    }
    if (!locked.supportHash().equals(current.supportHash())) {
      causes.add(ImpactCause.SUPPORT);
    }
    if (!locked.isManual() && !locked.templateId().equals(current.templateId())) {
      causes.add(ImpactCause.TEMPLATE);
    }
    if (causes.isEmpty()) {
      causes.add(ImpactCause.PENDING);
    }
    return causes;
  }
}
