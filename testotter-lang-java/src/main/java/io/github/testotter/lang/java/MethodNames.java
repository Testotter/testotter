package io.github.testotter.lang.java;

import io.github.testotter.model.Clause;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Spec;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import javax.lang.model.SourceVersion;

/**
 * The test method names of a spec's clauses (LLD §9.1, T10.10): the clause title in lower camel
 * case, {@code ## REFUND-001 Full refund} → {@code fullRefund}.
 */
public final class MethodNames {

  private MethodNames() {}

  /**
   * Returns the method name of every clause of a spec.
   *
   * @param spec the spec
   * @return the names by clause ID, in clause order
   */
  public static Map<ClauseId, String> of(final Spec spec) {
    final Map<ClauseId, String> names = new LinkedHashMap<>();
    for (final Clause clause : spec.clauses()) {
      names.put(clause.id(), name(clause.id(), clause.title()));
    }
    return Collections.unmodifiableMap(names);
  }

  /**
   * The method name of a clause.
   *
   * <ul>
   *   <li>The title is split into words at every character that is not a letter or a digit. The
   *       first word is lower-cased (a word in capitals entirely, otherwise only its first
   *       character); every other word starts with an upper-case character and keeps the rest.
   *   <li>A name that starts with a digit, or is a keyword, a literal or {@code yield}, is prefixed
   *       with the ID prefix in lower case: {@code REFUND-003 30 days} → {@code refund30Days}.
   *   <li>A title without letters or digits gives the ID in lower case without the hyphen: {@code
   *       refund003}.
   * </ul>
   *
   * @param id the clause ID
   * @param title the clause title
   * @return the method name
   */
  public static String name(final ClauseId id, final String title) {
    final List<String> words = words(title);
    if (words.isEmpty()) {
      return id.value().replace("-", "").toLowerCase(Locale.ROOT);
    }
    final StringBuilder name = new StringBuilder(title.length());
    name.append(first(words.getFirst()));
    words.subList(1, words.size()).forEach(word -> name.append(capitalized(word)));
    final String camel = name.toString();
    if (valid(camel)) {
      return camel;
    }
    final String prefix = id.value().substring(0, id.value().indexOf('-'));
    return prefix.toLowerCase(Locale.ROOT) + capitalized(camel);
  }

  private static boolean valid(final String name) {
    return SourceVersion.isName(name, SourceVersion.RELEASE_21) && !"yield".equals(name);
  }

  private static List<String> words(final String title) {
    final List<String> words = new ArrayList<>();
    final StringBuilder word = new StringBuilder();
    title
        .codePoints()
        .forEach(point -> {
          if (Character.isLetterOrDigit(point)) {
            word.appendCodePoint(point);
          } else if (!word.isEmpty()) {
            words.add(word.toString());
            word.setLength(0);
          }
        });
    if (!word.isEmpty()) {
      words.add(word.toString());
    }
    return words;
  }

  private static String first(final String word) {
    if (word.equals(word.toUpperCase(Locale.ROOT))) {
      return word.toLowerCase(Locale.ROOT);
    }
    final int end = word.offsetByCodePoints(0, 1);
    return word.substring(0, end).toLowerCase(Locale.ROOT) + word.substring(end);
  }

  private static String capitalized(final String word) {
    final int end = word.offsetByCodePoints(0, 1);
    return word.substring(0, end).toUpperCase(Locale.ROOT) + word.substring(end);
  }
}
