package io.github.testotter.gradle;

import java.io.File;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import org.gradle.api.InvalidUserDataException;
import org.gradle.api.file.FileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.MapProperty;
import org.gradle.api.provider.Property;

/**
 * Collects override values by key (LLD §16.3): a scalar when it is set, a list, map or file
 * collection when it is not empty; files as project-relative paths with {@code /}.
 */
final class OverrideValues {

  private final Path projectDir;
  private final Map<String, Object> values = new TreeMap<>();

  OverrideValues(final Path projectDir) {
    this.projectDir = projectDir.toAbsolutePath().normalize();
  }

  /** The values, in key order. */
  Map<String, Object> asMap() {
    return Collections.unmodifiableMap(new TreeMap<>(values));
  }

  void scalar(final String key, final Property<?> property) {
    if (property.isPresent()) {
      values.put(key, property.get());
    }
  }

  void list(final String key, final ListProperty<String> property) {
    final List<String> list = property.getOrElse(List.of());
    if (!list.isEmpty()) {
      values.put(key, List.copyOf(list));
    }
  }

  void map(final String key, final MapProperty<String, String> property) {
    final Map<String, String> map = property.getOrElse(Map.of());
    if (!map.isEmpty()) {
      values.put(key, Map.copyOf(map));
    }
  }

  void files(final String key, final FileCollection files) {
    final List<String> paths = files.getFiles().stream().map(this::relative).sorted().toList();
    if (!paths.isEmpty()) {
      values.put(key, paths);
    }
  }

  void file(final String key, final RegularFileProperty file) {
    if (file.isPresent()) {
      values.put(key, relative(file.get().getAsFile()));
    }
  }

  private String relative(final File file) {
    final Path path = file.toPath().toAbsolutePath().normalize();
    if (!path.startsWith(projectDir) || path.equals(projectDir)) {
      throw new InvalidUserDataException(
          "testotter: " + path + " is not inside the project directory " + projectDir);
    }
    return projectDir.relativize(path).toString().replace('\\', '/');
  }
}
