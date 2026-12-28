package io.github.testotter.core.steering;

import io.github.testotter.model.Level;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import org.snakeyaml.engine.v2.nodes.MappingNode;
import org.snakeyaml.engine.v2.nodes.Node;
import org.snakeyaml.engine.v2.nodes.NodeTuple;
import org.snakeyaml.engine.v2.nodes.ScalarNode;
import org.snakeyaml.engine.v2.nodes.SequenceNode;
import org.snakeyaml.engine.v2.nodes.Tag;

/** Reads the front matter mapping of a steering file into a {@link RuleSet}. Not thread-safe. */
final class RuleSetReader {

  /** Rule-set and rule IDs: lower-case words joined by {@code .} or {@code -}. */
  static final Pattern ID = Pattern.compile("[a-z0-9]++(?:[.-][a-z0-9]++)*+");

  /** Prefix of the synthetic rule sets made from clause {@code > impl:} notes (LLD §7.2). */
  static final String CLAUSE_PREFIX = "clause.";

  private static final Set<String> KEYS =
      Set.of("id", "title", "appliesTo", "overrides", "optional", "rules");
  private static final Set<String> RULE_KEYS = Set.of("id", "lint");

  private final String origin;
  private final YamlProblems problems;
  private final LintCheckReader lints;

  RuleSetReader(final String origin) {
    this.origin = origin;
    this.problems = new YamlProblems(origin);
    this.lints = new LintCheckReader(problems);
  }

  RuleSet read(final MappingNode mapping, final String body) {
    final Map<String, Node> values = entries(mapping, KEYS, "");
    final Optional<String> id =
        required(values, "id", YamlProblems.FIRST_YAML_LINE).flatMap(node -> id(node, "id", true));
    final String title =
        values.containsKey("title")
            ? problems.scalar(values.get("title"), "'title' must be a string").orElse("")
            : "";
    final List<Level> appliesTo =
        values.containsKey("appliesTo") ? levels(values.get("appliesTo")) : List.of(Level.values());
    final List<String> overrides =
        values.containsKey("overrides") ? overrides(values.get("overrides")) : List.of();
    final boolean optional = values.containsKey("optional") && bool(values.get("optional"));
    final List<SteeringRule> rules =
        values.containsKey("rules") ? rules(values.get("rules")) : List.of();
    problems.throwIfAny();
    final String setId = id.orElseThrow();
    return new RuleSet(
        setId,
        title.isEmpty() ? setId : title,
        appliesTo,
        overrides,
        optional,
        rules,
        body,
        origin);
  }

  /** Reads a mapping's entries, reporting duplicate and unknown keys. */
  private Map<String, Node> entries(
      final MappingNode mapping, final Set<String> known, final String context) {
    final Map<String, Node> values = new LinkedHashMap<>();
    for (final NodeTuple tuple : mapping.getValue()) {
      // The engine rejects non-scalar keys while composing.
      final String key = ((ScalarNode) tuple.getKeyNode()).getValue();
      if (!known.contains(key)) {
        problems.report(tuple.getKeyNode(), "unknown " + context + "key '" + key + "'");
      } else if (values.putIfAbsent(key, tuple.getValueNode()) != null) {
        problems.report(tuple.getKeyNode(), "duplicate " + context + "key '" + key + "'");
      }
    }
    return values;
  }

  private Optional<Node> required(
      final Map<String, Node> values, final String key, final int lineIfAbsent) {
    final Node node = values.get(key);
    if (node == null || YamlProblems.isNull(node)) {
      problems.report(
          node == null ? lineIfAbsent : YamlProblems.line(node), "missing key '" + key + "'");
      return Optional.empty();
    }
    return Optional.of(node);
  }

  private Optional<String> id(final Node node, final String key, final boolean ruleSet) {
    final Optional<String> text = problems.scalar(node, "'" + key + "' must be a string");
    if (text.isPresent() && !ID.matcher(text.get()).matches()) {
      problems.report(
          node,
          "'" + key + "' must be lower-case words joined by '.' or '-': '" + text.get() + "'");
      return Optional.empty();
    }
    if (ruleSet && text.isPresent() && text.get().startsWith(CLAUSE_PREFIX)) {
      problems.report(
          node, "rule-set IDs starting with '" + CLAUSE_PREFIX + "' are reserved for clause notes");
      return Optional.empty();
    }
    return text;
  }

  private boolean bool(final Node node) {
    if (node instanceof ScalarNode scalar && Tag.BOOL.equals(scalar.getTag())) {
      return Boolean.parseBoolean(scalar.getValue().toLowerCase(Locale.ROOT));
    }
    problems.report(node, "'optional' must be true or false");
    return false;
  }

  private List<Level> levels(final Node node) {
    final List<Node> items = problems.sequence(node, "appliesTo");
    if (node instanceof SequenceNode && items.isEmpty()) {
      problems.report(node, "'appliesTo' must name at least one level");
    }
    final Set<Level> levels = EnumSet.noneOf(Level.class);
    for (final Node item : items) {
      problems
          .scalar(item, "'appliesTo' entries must be unit or integration")
          .ifPresent(text -> level(item, text).ifPresent(levels::add));
    }
    return levels.isEmpty() ? List.of(Level.values()) : List.copyOf(levels);
  }

  private Optional<Level> level(final Node node, final String text) {
    return switch (text) {
      case "unit" -> Optional.of(Level.UNIT);
      case "integration" -> Optional.of(Level.INTEGRATION);
      default -> {
        problems.report(node, "unknown level '" + text + "' (expected unit or integration)");
        yield Optional.empty();
      }
    };
  }

  private List<String> overrides(final Node node) {
    final List<String> ids = new ArrayList<>();
    for (final Node item : problems.sequence(node, "overrides")) {
      id(item, "overrides", false).ifPresent(ids::add);
    }
    return ids;
  }

  private List<SteeringRule> rules(final Node node) {
    final List<SteeringRule> rules = new ArrayList<>();
    final Set<String> seen = new HashSet<>();
    for (final Node item : problems.sequence(node, "rules")) {
      if (item instanceof MappingNode mapping) {
        rule(mapping, seen).ifPresent(rules::add);
      } else {
        problems.report(item, "each rule must be a mapping with 'id' and optional 'lint'");
      }
    }
    return rules;
  }

  private Optional<SteeringRule> rule(final MappingNode mapping, final Set<String> seen) {
    final Map<String, Node> values = entries(mapping, RULE_KEYS, "rule ");
    final Optional<String> id =
        required(values, "id", YamlProblems.line(mapping)).flatMap(node -> id(node, "id", false));
    final Optional<LintCheck> lint =
        values.containsKey("lint") ? lints.read(values.get("lint")) : Optional.empty();
    if (id.isPresent() && !seen.add(id.get())) {
      problems.report(values.get("id"), "duplicate rule ID '" + id.get() + "'");
      return Optional.empty();
    }
    return id.map(ruleId -> new SteeringRule(ruleId, lint));
  }
}
