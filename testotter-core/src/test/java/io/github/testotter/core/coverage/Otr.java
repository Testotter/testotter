package io.github.testotter.core.coverage;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** Builds small Open Test Reporting events files for tests. */
final class Otr {

  private final List<String> events = new ArrayList<>();

  /** Adds a started event with a method source. */
  Otr started(final int id, final String className, final String methodName) {
    events.add(
        "<e:started id=\"%d\" name=\"n%d\"><sources><java:methodSource className=\"%s\" methodName=\"%s\"/></sources></e:started>"
            .formatted(id, id, className, methodName));
    return this;
  }

  /** Adds a finished event with a result status. */
  Otr finished(final int id, final String status) {
    events.add("<e:finished id=\"%d\"><result status=\"%s\"/></e:finished>".formatted(id, status));
    return this;
  }

  /** Adds raw XML. */
  Otr raw(final String xml) {
    events.add(xml);
    return this;
  }

  /** Returns the document text. */
  String text() {
    return """
    <?xml version="1.0" ?>
    <e:events xmlns="https://schemas.opentest4j.org/reporting/core/0.2.0" \
    xmlns:e="https://schemas.opentest4j.org/reporting/events/0.2.0" \
    xmlns:java="https://schemas.opentest4j.org/reporting/java/0.2.0">
    """
        + String.join("\n", events)
        + "\n</e:events>\n";
  }

  /** Writes the document to {@code dir/name}, creating directories. */
  Path write(final Path dir, final String name) throws IOException {
    final Path file = dir.resolve(name);
    Files.createDirectories(file.getParent());
    Files.writeString(file, text(), StandardCharsets.UTF_8);
    return file;
  }
}
