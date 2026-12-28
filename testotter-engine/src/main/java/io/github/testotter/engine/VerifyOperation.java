package io.github.testotter.engine;

import io.github.testotter.core.project.ProjectSnapshot;
import io.github.testotter.core.verify.Outcome;
import io.github.testotter.core.verify.VerifyJson;
import io.github.testotter.core.verify.VerifyPolicy;
import io.github.testotter.core.verify.VerifyReport;
import io.github.testotter.core.verify.VerifyState;
import io.github.testotter.engine.config.TestotterConfig;
import io.github.testotter.spi.report.ReportKind;

/** {@link TestotterEngine#verify} (LLD §12). */
final class VerifyOperation {

  private VerifyOperation() {}

  static VerifyResult run(final EngineContext context) {
    context.check("verify");
    final ProjectSnapshot snapshot = context.snapshot();
    final VerifyReport report =
        VerifyReport.judge(
            context.verify(snapshot), policy(context.config()), context.env().clock());
    final String json = VerifyJson.toJson(report);
    context.publish(ReportKind.VERIFY, json);
    return new VerifyResult(report, snapshot.invalidSpecs(), json);
  }

  /** The outcomes of {@code verify.inputsChanged} and {@code verify.orphans.failOnNew} (§12.3). */
  static VerifyPolicy policy(final TestotterConfig config) {
    VerifyPolicy policy = VerifyPolicy.defaults();
    if (config.verify().inputsChanged() == TestotterConfig.InputsChanged.FAIL) {
      policy = policy.with(VerifyState.INPUTS_CHANGED, Outcome.FAIL);
    }
    if (!config.verify().orphans().failOnNew()) {
      policy = policy.with(VerifyState.ORPHAN_NEW, Outcome.WARN);
    }
    return policy;
  }
}
