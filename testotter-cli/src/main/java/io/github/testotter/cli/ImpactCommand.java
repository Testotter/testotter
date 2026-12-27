package io.github.testotter.cli;

import io.github.testotter.engine.ImpactEntry;
import io.github.testotter.engine.ImpactOptions;
import io.github.testotter.engine.ImpactResult;
import io.github.testotter.engine.TestotterEngine;
import java.util.stream.Collectors;
import picocli.CommandLine.Command;

/** {@code testotter impact}. */
@Command(name = "impact", description = "Lists the clauses whose generation inputs changed.")
final class ImpactCommand extends EngineCommand {

  @Override
  CommandOutput run(final TestotterEngine engine, final CliPaths paths) {
    final ImpactResult result = engine.impact(new ImpactOptions());
    final StringBuilder text = new StringBuilder(128);
    for (final ImpactEntry entry : result.clauses()) {
      text.append(entry.spec())
          .append(' ')
          .append(entry.clause().value())
          .append(": ")
          .append(entry.causes().stream().map(ResultJson::cause).collect(Collectors.joining(", ")))
          .append('\n');
    }
    text.append("Testotter impact: ").append(result.clauses().size()).append(" clause(s)\n");
    return new CommandOutput(text.toString(), ResultJson.impact(result), result.failed());
  }
}
