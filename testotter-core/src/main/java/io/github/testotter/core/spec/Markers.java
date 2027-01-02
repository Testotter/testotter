package io.github.testotter.core.spec;

import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Reads the {@code renamed-from} and {@code pending} markers of one clause (LLD §5.3). */
final class Markers {

  private static final Pattern MARKER = SpecSyntax.MARKER;
  private static final Pattern ATTRIBUTE =
      Pattern.compile("(?<![A-Za-z])([A-Za-z]++)=(\"[^\"]*+\"|[^\\s\"]*+)");
  private static final String RENAMED_FROM_MARKER = "renamed-from";
  private static final String PENDING_MARKER = "pending";

  private final List<MarkerError> errors;
  private Optional<ClauseId> renamedFrom = Optional.empty();
  private Optional<Pending> pending = Optional.empty();
  private boolean pendingSeen;

  Markers(final List<MarkerError> errors) {
    this.errors = errors;
  }

  /**
   * Reads the markers on a line.
   *
   * @return the line with its markers removed
   */
  String scan(final String text, final int line) {
    final Matcher matcher = MARKER.matcher(text);
    while (matcher.find()) {
      final String name = matcher.group(1);
      final String argument = matcher.group(2).strip();
      switch (name) {
        case RENAMED_FROM_MARKER -> renamed(argument, line);
        case PENDING_MARKER -> pending(argument, line);
        default ->
            errors.add(new MarkerError(line, name, "unknown marker 'testotter:" + name + "'"));
      }
    }
    return MARKER.matcher(text).replaceAll("");
  }

  Optional<ClauseId> renamedFrom() {
    return renamedFrom;
  }

  Optional<Pending> pending() {
    return pending;
  }

  private void renamed(final String argument, final int line) {
    if (renamedFrom.isPresent()) {
      errors.add(
          new MarkerError(
              line, RENAMED_FROM_MARKER, "a clause has at most one renamed-from marker"));
    } else if (ClauseId.isValid(argument)) {
      renamedFrom = Optional.of(new ClauseId(argument));
    } else {
      errors.add(
          new MarkerError(
              line,
              RENAMED_FROM_MARKER,
              "renamed-from needs one clause ID, not '" + argument + "'"));
    }
  }

  private void pending(final String argument, final int line) {
    if (pendingSeen) {
      errors.add(new MarkerError(line, PENDING_MARKER, "a clause has at most one pending marker"));
      return;
    }
    pendingSeen = true;
    final Map<String, String> attributes = new LinkedHashMap<>();
    final Matcher matcher = ATTRIBUTE.matcher(argument);
    while (matcher.find()) {
      attributes.put(matcher.group(1), unquote(matcher.group(2)));
    }
    final String rest = ATTRIBUTE.matcher(argument).replaceAll("").strip();
    if (!rest.isEmpty() || !attributes.keySet().equals(java.util.Set.of("ticket", "until"))) {
      errors.add(
          new MarkerError(
              line,
              PENDING_MARKER,
              "pending needs exactly ticket=… until=YYYY-MM-DD, not '" + argument + "'"));
      return;
    }
    try {
      pending =
          Optional.of(
              new Pending(attributes.get("ticket"), LocalDate.parse(attributes.get("until"))));
    } catch (DateTimeParseException e) {
      errors.add(
          new MarkerError(
              line,
              PENDING_MARKER,
              "pending until must be an ISO date (YYYY-MM-DD), not '"
                  + attributes.get("until")
                  + "'"));
    }
  }

  private static String unquote(final String value) {
    return value.startsWith("\"") ? value.substring(1, value.length() - 1) : value;
  }
}
