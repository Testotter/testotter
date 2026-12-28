package io.github.testotter.cli;

import io.github.testotter.engine.TestotterEngine;
import java.util.Optional;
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
    final CliPaths paths =
        new CliPaths(spec.commandLine(), context.workingDir(), options.projectDir());
    try (LaunchedEngine launched =
        EngineLauncher.open(paths, options, context, runtimeClasspath(options))) {
      final CommandOutput output = run(launched.engine(), paths);
      context.out().print(output.in(options.format()));
      return output.failed() ? 1 : 0;
    }
  }

  /**
   * The runtime class path of generated tests, for the generation command only.
   *
   * @param options the common options
   * @return empty for a deterministic command, which never opens the generation class path
   */
  Optional<String> runtimeClasspath(final CommonOptions options) {
    return Optional.empty();
  }

  /**
   * Runs the operation.
   *
   * @param engine the engine of the project
   * @param paths resolves the command's own path options
   * @return the output
   */
  abstract CommandOutput run(TestotterEngine engine, CliPaths paths);
}
