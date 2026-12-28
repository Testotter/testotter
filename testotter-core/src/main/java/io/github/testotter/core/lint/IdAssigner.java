package io.github.testotter.core.lint;

import io.github.testotter.core.spec.FrontMatter;
import io.github.testotter.core.spec.ParsedSpec;
import io.github.testotter.core.spec.UnidentifiedHeading;
import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Computes the TOL001 fixes of a module: the next free clause ID for every heading without one (LLD
 * §6). Not thread-safe.
 */
final class IdAssigner {

  private static final Pattern PREFIX = Pattern.compile("[A-Z][A-Z0-9]{1,15}");
  private static final Pattern NOT_ALPHANUMERIC = Pattern.compile("[^A-Z0-9]");
  private static final Pattern ATX_PREFIX = Pattern.compile("^(\\s{0,3}+#{2}\\s++)(.*)$");
  private static final Pattern LEADING_SPACE = Pattern.compile("^(\\s*+)(.*)$");
  private static final int MAX_PREFIX = 16;
  private static final int MIN_DIGITS = 3;
  private static final String[] NO_LINES = {};

  /** Highest number used per prefix in the module and its lock files. */
  private final Map<String, Integer> highest = new HashMap<>();

  IdAssigner(final SpecSet specs, final LockLookup locks) {
    for (final ParsedSpec spec : specs.specs()) {
      spec.clauses().stream().map(Clause::id).forEach(this::use);
      for (final ClauseId key : locks.keys(spec.path())) {
        use(key);
        locks.previousIds(spec.path(), key).forEach(this::use);
      }
    }
  }

  /** Returns the fix of every heading without ID in the spec, empty where none is possible. */
  Map<UnidentifiedHeading, Optional<Fix>> fixes(final ParsedSpec spec) {
    final Optional<String> prefix = prefix(spec);
    final String[] lines = spec.unidentifiedHeadings().isEmpty() ? NO_LINES : lines(spec);
    final Map<UnidentifiedHeading, Optional<Fix>> fixes = new HashMap<>();
    for (final UnidentifiedHeading heading : spec.unidentifiedHeadings()) {
      fixes.put(heading, prefix.flatMap(p -> fix(p, heading, lines[heading.line() - 1])));
    }
    return fixes;
  }

  private Optional<Fix> fix(
      final String prefix, final UnidentifiedHeading heading, final String line) {
    if (heading.text().isBlank() || ClauseId.isValid(heading.text())) {
      return Optional.empty();
    }
    final int number = highest.merge(prefix, 1, (old, one) -> old + one);
    final String digits = String.format(Locale.ROOT, "%0" + MIN_DIGITS + "d", number);
    final String id = prefix + "-" + digits;
    if (!ClauseId.isValid(id)) {
      return Optional.empty();
    }
    final Matcher atx = ATX_PREFIX.matcher(line);
    final Matcher plain = LEADING_SPACE.matcher(line);
    final String replacement =
        atx.matches()
            ? atx.group(1) + id + " " + atx.group(2)
            : plain.replaceFirst(m -> Matcher.quoteReplacement(m.group(1) + id + " " + m.group(2)));
    return Optional.of(new Fix(heading.line(), Optional.of(replacement)));
  }

  /** {@code idPrefix}, else the dominant prefix of the spec's clauses, else the file name. */
  private static Optional<String> prefix(final ParsedSpec spec) {
    final Optional<String> declared = SpecFacts.frontMatter(spec).flatMap(FrontMatter::idPrefix);
    final String candidate =
        declared.or(() -> dominantPrefix(spec)).orElseGet(() -> fromFileName(spec.path()));
    return Optional.of(candidate).filter(p -> PREFIX.matcher(p).matches());
  }

  private static Optional<String> dominantPrefix(final ParsedSpec spec) {
    final Map<String, Long> counts =
        spec.clauses().stream()
            .map(clause -> prefixOf(clause.id()))
            .collect(Collectors.groupingBy(Function.identity(), Collectors.counting()));
    return counts.entrySet().stream()
        .sorted(
            Map.Entry.<String, Long>comparingByValue(Comparator.reverseOrder())
                .thenComparing(Map.Entry.comparingByKey()))
        .map(Map.Entry::getKey)
        .findFirst();
  }

  /** {@code specs/refund-window.md} → {@code REFUNDWINDOW}. */
  static String fromFileName(final String path) {
    final String name = path.substring(path.lastIndexOf('/') + 1);
    final int dot = name.lastIndexOf('.');
    final String stem = dot > 0 ? name.substring(0, dot) : name;
    final String upper = NOT_ALPHANUMERIC.matcher(stem.toUpperCase(Locale.ROOT)).replaceAll("");
    return upper.length() > MAX_PREFIX ? upper.substring(0, MAX_PREFIX) : upper;
  }

  private void use(final ClauseId id) {
    final String value = id.value();
    final int dash = value.lastIndexOf('-');
    highest.merge(value.substring(0, dash), Integer.parseInt(value.substring(dash + 1)), Math::max);
  }

  private static String prefixOf(final ClauseId id) {
    return id.value().substring(0, id.value().lastIndexOf('-'));
  }

  private static String[] lines(final ParsedSpec spec) {
    return Stream.of(spec.file().text().split("\\R", -1)).toArray(String[]::new);
  }
}
