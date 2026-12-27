package io.github.testotter.cli;

import io.github.testotter.engine.LockOptions;
import io.github.testotter.engine.LockRefusal;
import io.github.testotter.engine.LockResult;
import io.github.testotter.engine.TestotterEngine;
import io.github.testotter.model.ClauseId;
import java.nio.file.Path;
import java.util.Optional;
import picocli.CommandLine.Command;
import picocli.CommandLine.Option;

/** {@code testotter lock --spec <path> [--clause <id>]}. */
@Command(name = "lock", description = "Locks hand-edited managed tests of a specification.")
final class LockCommand extends EngineCommand {

  @Option(
      names = "--spec",
      required = true,
      paramLabel = "<path>",
      description = "The specification file, inside the project.")
  private Path spec;

  @Option(
      names = "--clause",
      paramLabel = "<id>",
      description = "Only this clause (default: every clause of the specification).")
  private String clause;

  @Override
  CommandOutput run(final TestotterEngine engine, final CliPaths paths) {
    final LockResult result =
        engine.lock(
            new LockOptions(
                paths.inProject("--spec", spec), Optional.ofNullable(clause).map(ClauseId::new)));
    final StringBuilder text = new StringBuilder(128);
    result.locked().forEach(id -> text.append("locked ").append(id.value()).append('\n'));
    for (final LockRefusal refusal : result.refused()) {
      text.append("refused ")
          .append(refusal.clause().value())
          .append(": ")
          .append(refusal.reason())
          .append('\n');
    }
    text.append("Testotter lock: ")
        .append(result.spec())
        .append(", ")
        .append(result.locked().size())
        .append(" locked, ")
        .append(result.refused().size())
        .append(" refused\n");
    return new CommandOutput(text.toString(), ResultJson.lock(result), result.failed());
  }
}
