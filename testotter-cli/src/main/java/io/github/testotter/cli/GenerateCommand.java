package io.github.testotter.cli;

import io.github.testotter.engine.GenerateOptions;
import io.github.testotter.engine.GenerateResult;
import io.github.testotter.engine.TestotterEngine;
import io.github.testotter.model.ClauseId;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.generate.ClauseResult;
import io.github.testotter.spi.generate.ClauseStatus;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import picocli.CommandLine.Command;
import picocli.CommandLine.ITypeConverter;
import picocli.CommandLine.Option;
import picocli.CommandLine.TypeConversionException;

/**
 * {@code testotter generate [--spec <path>]… [--clause <id>]… [--force] [--tdd] [--strict]
 * [--dry-run] [--debug-prompts] [--runtime-classpath <path>]} (LLD §10, §27). The only command that
 * opens the generation class path {@code lib/generate/}.
 */
@Command(name = "generate", description = "Generates managed tests with the configured agent.")
final class GenerateCommand extends EngineCommand {

  @Option(
      names = "--spec",
      paramLabel = "<path>",
      description = "Only this specification, inside the project; repeatable (default: every one).")
  private List<Path> specs = new ArrayList<>();

  @Option(
      names = "--clause",
      paramLabel = "<id>",
      converter = ClauseIds.class,
      description = "Only this clause; repeatable (default: every clause).")
  private List<ClauseId> clauses = new ArrayList<>();

  @Option(names = "--force", description = "Regenerate clauses that are up to date.")
  private boolean force;

  @Option(names = "--tdd", description = "Generate red tests for pending clauses.")
  private boolean tdd;

  @Option(
      names = "--strict",
      description = "Fail if a clause is ambiguous, failed, blocked or skipped by the budget.")
  private boolean strict;

  @Option(names = "--dry-run", description = "Plan and render the prompts; write only the report.")
  private boolean dryRun;

  @Option(
      names = "--debug-prompts",
      description = "Keep every prompt under build/testotter/generate/prompts.")
  private boolean debugPrompts;

  @Option(
      names = "--runtime-classpath",
      paramLabel = "<path>",
      description = "The runtime class path of the generated tests (default: --classpath).")
  private String runtimeClasspath;

  @Override
  Optional<String> runtimeClasspath(final CommonOptions options) {
    return Optional.of(runtimeClasspath == null ? options.classpath() : runtimeClasspath);
  }

  @Override
  CommandOutput run(final TestotterEngine engine, final CliPaths paths) {
    final GenerateResult result =
        engine.generate(
            new GenerateOptions(
                specs.stream().map(spec -> paths.inProject("--spec", spec)).toList(),
                clauses,
                force,
                tdd,
                strict,
                dryRun,
                debugPrompts));
    final StringBuilder text = new StringBuilder(256);
    for (final ClauseResult clause : result.clauses()) {
      text.append(clause.status().name())
          .append(' ')
          .append(clause.specPath())
          .append(' ')
          .append(clause.clause().value());
      clause.detail().ifPresent(detail -> text.append(": ").append(detail));
      text.append('\n');
    }
    final Usage usage = result.usage();
    text.append("Testotter generate: ")
        .append(result.count(ClauseStatus.ACCEPTED))
        .append(" accepted, ")
        .append(result.count(ClauseStatus.AMBIGUOUS))
        .append(" ambiguous, ")
        .append(result.count(ClauseStatus.FAILED))
        .append(" failed, ")
        .append(result.count(ClauseStatus.SKIPPED))
        .append(" skipped, ")
        .append(result.count(ClauseStatus.BLOCKED_BY_POLICY))
        .append(" blocked; ")
        .append(usage.inputTokens() + usage.outputTokens())
        .append(" tokens, $")
        .append(usage.costUsd().toPlainString())
        .append('\n');
    return new CommandOutput(text.toString(), result.json(), result.failed());
  }

  /** Converts {@code --clause} values; an invalid ID is a usage error. */
  static final class ClauseIds implements ITypeConverter<ClauseId> {
    @Override
    public ClauseId convert(final String value) {
      try {
        return new ClauseId(value);
      } catch (IllegalArgumentException e) {
        final TypeConversionException invalid = new TypeConversionException(e.getMessage());
        invalid.initCause(e);
        throw invalid;
      }
    }
  }
}
