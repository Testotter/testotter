package io.github.testotter.cli;

import io.github.testotter.engine.TestotterEngine;
import io.github.testotter.engine.config.EffectiveConfig;
import picocli.CommandLine.Command;

/** {@code testotter config}: every effective value with its source. */
@Command(name = "config", description = "Prints the effective configuration and its sources.")
final class ConfigCommand extends EngineCommand {

  @Override
  CommandOutput run(final TestotterEngine engine, final CliPaths paths) {
    final EffectiveConfig config = engine.effectiveConfig();
    return new CommandOutput(config.render(), ResultJson.config(config), false);
  }
}
