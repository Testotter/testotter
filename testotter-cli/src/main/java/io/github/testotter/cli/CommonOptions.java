package io.github.testotter.cli;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import picocli.CommandLine.Option;

/** The options every command accepts (LLD §27). */
final class CommonOptions {

  @Option(
      names = "--project-dir",
      paramLabel = "<dir>",
      description = "The project root (default: the working directory).")
  private Path projectDir = Path.of("");

  @Option(
      names = "--config",
      paramLabel = "<file>",
      description = "The configuration file, relative to the project (default: testotter.yaml).")
  private Path config;

  @Option(
      names = "--extensions-dir",
      paramLabel = "<dir>",
      description = "A directory of extension JARs; repeatable.")
  private List<Path> extensionsDirs = new ArrayList<>();

  @Option(
      names = "--classpath",
      paramLabel = "<path>",
      description = "The compile class path for subject and support resolution.")
  private String classpath = "";

  @Option(
      names = "--format",
      paramLabel = "text|json",
      description = "The output format: text or json (default: text).")
  private Format format = Format.TEXT;

  Path projectDir() {
    return projectDir.toAbsolutePath().normalize();
  }

  Optional<Path> config() {
    return Optional.ofNullable(config);
  }

  List<Path> extensionsDirs() {
    return List.copyOf(extensionsDirs);
  }

  String classpath() {
    return classpath;
  }

  Format format() {
    return format;
  }
}
