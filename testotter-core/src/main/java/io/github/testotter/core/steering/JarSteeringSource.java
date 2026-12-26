package io.github.testotter.core.steering;

import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Built-in source reading steering packs: the {@code testotter-steering/*.md} entries of JAR files
 * (LLD §7.2, §23.5), JAR by JAR in the given order and by entry name within a JAR. Packs form the
 * {@code PACK} layer.
 */
public final class JarSteeringSource implements SteeringSource {

  /** Directory of steering files inside a pack JAR. */
  public static final String PACK_DIRECTORY = "testotter-steering/";

  private final List<Path> jars;
  private final int order;

  /**
   * Creates a source.
   *
   * @param jars the pack JARs (the {@code testotterSteering} configuration), absolute or relative
   *     to the project
   * @param order the order within the pack layer; lower loads first
   */
  public JarSteeringSource(final List<Path> jars, final int order) {
    this.jars = List.copyOf(jars);
    this.order = order;
  }

  @Override
  public String id() {
    return "steering-jar";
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
    return SteeringLayer.PACK;
  }

  @Override
  public List<RuleSetDocument> load(final SteeringSourceContext context) {
    final List<RuleSetDocument> documents = new ArrayList<>();
    for (final Path jar : jars) {
      final Path file = context.projectDir().resolve(jar);
      try (ZipFile zip = new ZipFile(file.toFile(), StandardCharsets.UTF_8)) {
        final List<ZipEntry> entries =
            zip.stream()
                .map(ZipEntry.class::cast)
                .filter(JarSteeringSource::isSteeringFile)
                .sorted(Comparator.comparing(ZipEntry::getName))
                .toList();
        for (final ZipEntry entry : entries) {
          try (InputStream in = zip.getInputStream(entry)) {
            documents.add(
                new RuleSetDocument(
                    file.getFileName() + "!/" + entry.getName(),
                    new String(in.readAllBytes(), StandardCharsets.UTF_8)));
          }
        }
      } catch (IOException e) {
        throw DirectorySteeringSource.unreadable(file, e);
      }
    }
    return List.copyOf(documents);
  }

  private static boolean isSteeringFile(final ZipEntry entry) {
    final String name = entry.getName();
    return !entry.isDirectory()
        && name.startsWith(PACK_DIRECTORY)
        && name.endsWith(".md")
        && name.indexOf('/', PACK_DIRECTORY.length()) < 0;
  }
}
