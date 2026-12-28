package io.github.testotter.cli;

import io.github.testotter.engine.TestotterVersion;
import java.util.Objects;
import picocli.CommandLine.Command;
import picocli.CommandLine.IVersionProvider;
import picocli.CommandLine.ScopeType;

/** The {@code testotter} command; it only holds the subcommands (LLD §27). */
@Command(
    name = "testotter",
    mixinStandardHelpOptions = true,
    scope = ScopeType.INHERIT,
    versionProvider = RootCommand.Version.class,
    description = "Spec-based testing: lint, verify and report on executable specifications.",
    subcommands = {
      LintCommand.class,
      VerifyCommand.class,
      CoverageCommand.class,
      BaselineCommand.class,
      LockCommand.class,
      GenerateCommand.class,
      ImpactCommand.class,
      ConfigCommand.class
    })
final class RootCommand {

  private final CliContext context;

  RootCommand(final CliContext context) {
    this.context = Objects.requireNonNull(context, "context");
  }

  CliContext context() {
    return context;
  }

  /** The Testotter version for {@code --version}. */
  static final class Version implements IVersionProvider {
    @Override
    public String[] getVersion() {
      return new String[] {"testotter " + TestotterVersion.current()};
    }
  }
}
