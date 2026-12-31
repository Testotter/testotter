package io.github.testotter.lang.java.guardrail;

import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.regex.Pattern;

/**
 * The production and support types that a source text refers to, resolved as G010 resolves the
 * names of a generated file (LLD §10.4): the {@code types} of a subject model or support index (LLD
 * §23.10). A name that may come from several packages contributes every candidate; the JDK, the
 * test libraries and the types the text declares are left out.
 */
public final class ReferencedTypes {

  /**
   * A constructor without a body, as the canonical texts print them (LLD §9.4): {@code public
   * Name(int a);}. Java allows bodiless methods, but not bodiless constructors.
   */
  private static final Pattern BODILESS_CONSTRUCTOR =
      Pattern.compile(
          "(?m)^(\\s*(?:(?:public|protected|private)\\s+)?(?:<[^>]*>\\s*)?[A-Z]\\w*\\s*\\([^;{]*\\)"
              + "(?:\\s*throws\\s+[^;{]+)?)\\s*;\\s*$");

  private ReferencedTypes() {}

  /**
   * Returns the types a Java source refers to.
   *
   * @param source a compilation unit, such as the canonical text of one type (LLD §9.4), whose
   *     constructors may have no body
   * @return the fully qualified names, sorted; empty if the source does not parse
   */
  public static SortedSet<String> of(final String source) {
    final SortedSet<String> types = new TreeSet<>();
    JavaFile.parse(BODILESS_CONSTRUCTOR.matcher(source).replaceAll("$1 {}"))
        .file()
        .ifPresent(
            java -> TypeReferences.visit(java, (candidates, node) -> add(java, candidates, types)));
    return types;
  }

  private static void add(
      final JavaFile java, final Set<String> candidates, final SortedSet<String> types) {
    for (final String name : candidates) {
      if (!TypeReferences.library(name) && !TypeReferences.declared(java, name)) {
        types.add(name);
      }
    }
  }
}
