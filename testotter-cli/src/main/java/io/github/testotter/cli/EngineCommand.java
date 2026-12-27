package io.github.testotter.cli;

import io.github.testotter.engine.TestotterEngine;
import java.util.concurrent.Callable;
import picocli.CommandLine.Mixin;
import picocli.CommandLine.Model.CommandSpec;
import picocli.CommandLine.ParentCommand;
import picocli.CommandLine.Spec;

/**
 * A command that runs one engine operation (LLD §27): it opens the engine, prints the result in the
 * chosen format and exits with {@code 1} if the result failed, else {@code 0}.
 */
abstract class EngineCommand implements Callable<Integer> {

  @ParentCommand private RootCommand root;

  @Spec private CommandSpec spec;

  @Mixin private CommonOptions options;

  @Override
  public Integer call() {
    final CliContext context = root.context();
    try (TestotterEngine engine = EngineLauncher.open(spec.commandLine(), options, context)) {
      final CommandOutput output = run(engine);
      context.out().print(output.in(options.format()));
      return output.failed() ? 1 : 0;
    }
  }

  /**
   * Runs the operation.
   *
   * @param engine the engine of the project
   * @return the output
   */
  abstract CommandOutput run(TestotterEngine engine);
}
