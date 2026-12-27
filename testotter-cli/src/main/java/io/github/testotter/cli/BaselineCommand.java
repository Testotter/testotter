package io.github.testotter.cli;

import io.github.testotter.engine.BaselineOptions;
import io.github.testotter.engine.BaselineResult;
import io.github.testotter.engine.TestotterEngine;
import picocli.CommandLine.Command;

/** {@code testotter baseline}. */
@Command(name = "baseline", description = "Records the hand-written tests that have no clause.")
final class BaselineCommand extends EngineCommand {

  @Override
  CommandOutput run(final TestotterEngine engine, final CliPaths paths) {
    final BaselineResult result = engine.baseline(new BaselineOptions());
    final String text =
        "Testotter baseline: %s has %d test(s), %d added, %d removed\n"
            .formatted(
                result.file(),
                result.baseline().tests().size(),
                result.added().size(),
                result.removed().size());
    return new CommandOutput(text, ResultJson.baseline(result), result.failed());
  }
}
