package io.github.testotter.core.verify;

/** The state of a clause or a test after verification (LLD §12.2, HLD). */
public enum VerifyState {
  /** The test matches its lock entry and the clause and inputs are unchanged. */
  IN_SYNC,
  /** The clause has no test. */
  MISSING_TEST,
  /** The clause text changed since the test was generated. */
  SPEC_CHANGED,
  /** Steering, subject, support code, template or pending flag changed. */
  INPUTS_CHANGED,
  /** The test, its identity or the shared fixture code was edited by hand. */
  TEST_EDITED,
  /** A managed test belongs to a clause that no longer exists. */
  CLAUSE_REMOVED,
  /** The clause was renamed and its test and lock entry are not migrated yet. */
  RENAME_PENDING,
  /** More than one test claims the clause. */
  DUPLICATE_TEST,
  /** A hand-written test without a clause, accepted by the baseline. */
  ORPHAN_BASELINE,
  /** A hand-written test without a clause, not in the baseline. */
  ORPHAN_NEW,
  /** A hand-written test exempt by annotation or by an exclude glob. */
  EXEMPT,
  /** The clause is pending: no test yet, or a red test marked {@code @TestotterPending}. */
  PENDING
}
