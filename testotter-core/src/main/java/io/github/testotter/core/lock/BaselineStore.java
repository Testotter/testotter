package io.github.testotter.core.lock;

import io.github.testotter.model.TestotterException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.Objects;
import java.util.Optional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

/**
 * Reads and writes the baseline file, by default {@code testotter/baseline.json} (LLD §11.2), in
 * the same stable JSON format as lock files.
 */
public final class BaselineStore {

  /** Default baseline path, relative to the project. */
  public static final String DEFAULT_PATH = "testotter/baseline.json";

  private static final String FORMAT_KEY = "testotterBaseline";

  private final Path file;
  private final String name;

  /**
   * Creates a store.
   *
   * @param file the baseline file
   * @param name the file name used in messages, e.g. the repo-relative path
   */
  public BaselineStore(final Path file, final String name) {
    this.file = Objects.requireNonNull(file, "file");
    this.name = Objects.requireNonNull(name, "name");
  }

  /**
   * Reads the baseline.
   *
   * @return the baseline, or empty if the file does not exist
   * @throws TestotterException {@code TOE-101} for another format version, {@code TOE-102} if the
   *     file is malformed, {@code TOE-103} if it cannot be read
   */
  public Optional<Baseline> read() {
    final String text;
    try {
      text = new String(Files.readAllBytes(file), StandardCharsets.UTF_8);
    } catch (NoSuchFileException e) {
      return Optional.empty();
    } catch (IOException e) {
      throw LockErrors.ioFailed(name, e);
    }
    return Optional.of(parse(text));
  }

  /**
   * Writes the baseline, creating directories. Equal baselines give identical bytes.
   *
   * @param baseline the baseline
   * @throws TestotterException {@code TOE-103} if it cannot be written
   */
  public void write(final Baseline baseline) {
    final ObjectNode root = StableJson.MAPPER.createObjectNode();
    root.put(FORMAT_KEY, Baseline.FORMAT);
    root.put("createdAt", baseline.createdAt().toString());
    final ArrayNode tests = root.putArray("tests");
    baseline.tests().forEach(tests::add);
    try {
      final Path parent = file.toAbsolutePath().getParent();
      Files.createDirectories(parent);
      Files.writeString(file, StableJson.write(root), StandardCharsets.UTF_8);
    } catch (IOException e) {
      throw LockErrors.ioFailed(name, e);
    }
  }

  private Baseline parse(final String text) {
    final JsonNode root;
    try {
      root = StableJson.MAPPER.readTree(text);
    } catch (JacksonException e) {
      throw LockErrors.malformed(name, "not valid JSON: " + e.getOriginalMessage(), e);
    }
    if (!root.isObject()) {
      throw LockErrors.malformed(name, "expected a JSON object", null);
    }
    final JsonNode format = root.get(FORMAT_KEY);
    if (format == null || !format.isInt() || format.asInt() != Baseline.FORMAT) {
      throw new TestotterException(
          LockErrors.SCHEMA_MISMATCH,
          name + " has baseline format " + format + ", expected " + Baseline.FORMAT,
          "recreate the baseline with testotterBaseline");
    }
    final JsonFields fields = new JsonFields(name, root, "");
    final String created = fields.string("createdAt");
    final Instant createdAt;
    try {
      createdAt = Instant.parse(created);
    } catch (DateTimeParseException e) {
      throw fields.problem("'createdAt' must be an ISO-8601 instant: " + created, e);
    }
    return Baseline.of(
        createdAt,
        fields.list("tests", node -> node.isString() ? node.asString() : null, "strings"));
  }
}
