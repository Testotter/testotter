package io.github.testotter.cli;

import io.github.testotter.core.verify.ConsoleReport;
import io.github.testotter.core.verify.FixCommands;
import io.github.testotter.engine.TestotterEngine;
import io.github.testotter.engine.VerifyOptions;
import io.github.testotter.engine.VerifyResult;
import picocli.CommandLine.Command;

/** {@code testotter verify}. */
@Command(name = "verify", description = "Checks that the managed tests match the specifications.")
final class VerifyCommand extends EngineCommand {

  /** The commands the console report suggests (LLD §12.5). */
  static final FixCommands FIXES =
      new FixCommands(
          "testotter generate", "testotter lock", "testotter adopt", "testotter baseline");

  @Override
  CommandOutput run(final TestotterEngine engine, final CliPaths paths) {
    final VerifyResult result = engine.verify(new VerifyOptions());
    final StringBuilder text = new StringBuilder(new ConsoleReport(FIXES).format(result.report()));
    result
        .invalidSpecs()
        .forEach(spec ->
            text.append("  invalid specification ")
                .append(spec)
                .append("; testotter lint shows the errors\n"));
    return new CommandOutput(text.toString(), result.json(), result.failed());
  }
}
