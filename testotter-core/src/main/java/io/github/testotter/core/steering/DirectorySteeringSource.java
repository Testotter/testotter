package io.github.testotter.core.steering;

import io.github.testotter.model.TestotterException;
import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

/**
 * Built-in source reading {@code *.md} files under a directory, recursively, in path order (LLD
 * §23.5). A relative directory is resolved against the project; a missing directory yields nothing.
 */
public final class DirectorySteeringSource implements SteeringSource {

  /** Error code: a steering file or pack cannot be read. */
  public static final String READ_ERROR = "TOE-202";

  private final SteeringLayer layer;
  private final Path directory;
  private final int order;

  /**
   * Creates a source.
   *
   * @param layer the layer the files belong to ({@code REPO} for {@code testotter/steering/},
   *     {@code MODULE} for a module's)
   * @param directory the directory, absolute or relative to the project
   * @param order the order within the layer; lower loads first
   */
  public DirectorySteeringSource(final SteeringLayer layer, final Path directory, final int order) {
    this.layer = Objects.requireNonNull(layer, "layer");
    this.directory = Objects.requireNonNull(directory, "directory");
    this.order = order;
  }

  @Override
  public String id() {
    return "steering-directory";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public int order() {
    return order;
  }

  @Override
  public SteeringLayer layer() {
    return layer;
  }

  @Override
  public List<RuleSetDocument> load(final SteeringSourceContext context) {
    final Path project = context.projectDir();
    final Path root = project.resolve(directory);
    if (!Files.isDirectory(root)) {
      return List.of();
    }
    final List<Path> files;
    try (Stream<Path> walk = Files.walk(root)) {
      files =
          walk.filter(Files::isRegularFile)
              .filter(file -> file.getFileName().toString().endsWith(".md"))
              .sorted(Comparator.comparing(file -> slashes(root.relativize(file))))
              .toList();
    } catch (IOException | UncheckedIOException e) {
      throw unreadable(root, e);
    }
    final List<RuleSetDocument> documents = new ArrayList<>();
    for (final Path file : files) {
      try {
        documents.add(
            new RuleSetDocument(
                origin(project, file),
                new String(Files.readAllBytes(file), StandardCharsets.UTF_8)));
      } catch (IOException e) {
        throw unreadable(file, e);
      }
    }
    return List.copyOf(documents);
  }

  /** Project-relative path with {@code /} separators, or the absolute path outside the project. */
  private static String origin(final Path project, final Path file) {
    final Path normalized = file.toAbsolutePath().normalize();
    final Path base = project.toAbsolutePath().normalize();
    return slashes(normalized.startsWith(base) ? base.relativize(normalized) : normalized);
  }

  static String slashes(final Path path) {
    return path.toString().replace('\\', '/');
  }

  static TestotterException unreadable(final Path path, final Exception cause) {
    return new TestotterException(
        READ_ERROR,
        "cannot read steering source " + slashes(path) + ": " + cause.getMessage(),
        "check that the file exists and is readable",
        cause);
  }
}
