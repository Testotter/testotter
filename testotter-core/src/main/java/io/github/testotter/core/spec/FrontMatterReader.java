package io.github.testotter.core.spec;

import io.github.testotter.core.spec.FrontMatterError.Kind;
import io.github.testotter.model.Level;
import io.github.testotter.model.Pending;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;

/** Turns a front matter mapping into typed values, collecting every error. Not thread-safe. */
final class FrontMatterReader {

  private static final int FORMAT_VERSION = 1;
  private static final int FIRST_LINE = 1;
  private static final Set<String> KEYS =
      Set.of(
          "testotter",
          "level",
          "subject",
          "driver",
          "probes",
          "fixtures",
          "steering",
          "tags",
          "environment",
          "testClass",
          "idPrefix",
          "contextBodies",
          "pending");
  private static final Set<String> PENDING_KEYS = Set.of("ticket", "until");

  private final ErrorCollector errors = new ErrorCollector();
  private final List<UnknownKey> unknownKeys = new ArrayList<>();
  private final Map<String, Integer> keyLines = new LinkedHashMap<>();

  FrontMatterResult read(final MappingNode root, final int bodyLine) {
    final YamlValues values = new YamlValues(entries(root, "", KEYS), keyLines, errors);
    final Optional<Integer> version = formatVersion(values);
    final Optional<Level> level = level(values);
    final Optional<String> subject = values.string("subject");
    final Optional<String> driver = values.string("driver");
    level.ifPresent(l -> requireForLevel(l, l == Level.UNIT ? subject : driver));
    final FrontMatter frontMatter =
        new FrontMatter(
            version.orElse(FORMAT_VERSION),
            level.orElse(Level.UNIT),
            subject,
            driver,
            values.strings("probes"),
            values.strings("fixtures"),
            values.strings("steering"),
            values.strings("tags"),
            values.string("environment"),
            values.string("idPrefix"),
            values.string("testClass"),
            values.bool("contextBodies"),
            pending(values),
            unknownKeys,
            keyLines);
    return errors.isEmpty()
        ? new FrontMatterResult.Parsed(frontMatter, bodyLine)
        : new FrontMatterResult.Invalid(errors.sorted(), bodyLine);
  }

  /** Reads the keys of a mapping; top-level keys also record their line. */
  private Map<String, Node> entries(
      final MappingNode mapping, final String prefix, final Set<String> known) {
    final Map<String, Node> values = new LinkedHashMap<>();
    for (final NodeTuple tuple : mapping.getValue()) {
      // The engine rejects non-scalar keys while composing.
      final ScalarNode scalar = (ScalarNode) tuple.getKeyNode();
      final String key = prefix + scalar.getValue();
      if (values.containsKey(key)) {
        errors.add(Kind.DUPLICATE_KEY, key, scalar, "duplicate key '" + key + "'");
        continue;
      }
      if (!known.contains(scalar.getValue())) {
        unknownKeys.add(new UnknownKey(key, ErrorCollector.line(scalar)));
      }
      if (prefix.isEmpty()) {
        keyLines.put(key, ErrorCollector.line(scalar));
      }
      values.put(key, tuple.getValueNode());
    }
    return values;
  }

  private Optional<Integer> formatVersion(final YamlValues values) {
    final Optional<Node> node = values.required("testotter", FIRST_LINE);
    final Optional<Integer> version = node.flatMap(n -> values.integer("testotter", n));
    if (version.isPresent() && version.get() != FORMAT_VERSION) {
      errors.add(
          Kind.INVALID_VALUE,
          "testotter",
          node.get(),
          "unsupported format version " + version.get() + "; supported: " + FORMAT_VERSION);
    }
    return version;
  }

  private Optional<Level> level(final YamlValues values) {
    final Optional<Node> node = values.required("level", FIRST_LINE);
    final Optional<String> value = node.flatMap(n -> values.scalar("level", n, "a string"));
    if (value.isEmpty()) {
      return Optional.empty();
    }
    return switch (value.get()) {
      case "unit" -> Optional.of(Level.UNIT);
      case "integration" -> Optional.of(Level.INTEGRATION);
      default -> {
        errors.add(
            Kind.INVALID_VALUE,
            "level",
            node.get(),
            "level must be 'unit' or 'integration', not '" + value.get() + "'");
        yield Optional.empty();
      }
    };
  }

  /** Unit specs need {@code subject}, integration specs need {@code driver} (LLD §5.2). */
  private void requireForLevel(final Level level, final Optional<String> value) {
    final String key = level == Level.UNIT ? "subject" : "driver";
    if (value.isEmpty() && !errors.has(key)) {
      errors.add(
          Kind.MISSING_KEY,
          key,
          keyLines.get("level"),
          "missing key '"
              + key
              + "', required for "
              + level.name().toLowerCase(Locale.ROOT)
              + " specs");
    }
  }

  private Optional<Pending> pending(final YamlValues values) {
    final Optional<Node> node = values.optional("pending");
    if (node.isEmpty()) {
      return Optional.empty();
    }
    if (!(node.get() instanceof MappingNode mapping)) {
      errors.add(Kind.WRONG_TYPE, "pending", node.get(), "'pending' must be a map {ticket, until}");
      return Optional.empty();
    }
    final int line = keyLines.get("pending");
    final YamlValues fields =
        new YamlValues(entries(mapping, "pending.", PENDING_KEYS), Map.of(), errors);
    final Optional<String> ticket =
        fields
            .required("pending.ticket", line)
            .flatMap(n -> fields.scalar("pending.ticket", n, "a string"));
    final Optional<LocalDate> until =
        fields
            .required("pending.until", line)
            .flatMap(n -> fields.scalar("pending.until", n, "a date").flatMap(v -> date(v, n)));
    return ticket.flatMap(t -> until.map(u -> new Pending(t, u)));
  }

  private Optional<LocalDate> date(final String value, final Node node) {
    try {
      return Optional.of(LocalDate.parse(value));
    } catch (DateTimeParseException e) {
      errors.add(
          Kind.INVALID_VALUE,
          "pending.until",
          node,
          "'pending.until' must be an ISO date (YYYY-MM-DD), not '" + value + "'");
      return Optional.empty();
    }
  }
}
