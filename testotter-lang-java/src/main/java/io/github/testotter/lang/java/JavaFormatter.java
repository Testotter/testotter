package io.github.testotter.lang.java;

import com.google.googlejavaformat.java.Formatter;
import com.google.googlejavaformat.java.FormatterException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Formats managed test classes with google-java-format at the version pinned in the Testotter
 * release, in its default style, after sorting the imports and removing unused ones (LLD §10.6).
 * The formatter runs in process and needs the {@code jdk.compiler} exports of {@link #FLAGS}.
 */
final class JavaFormatter {

  /** The JVM flags that google-java-format needs on JDK 21 (LLD §10.6). */
  static final List<String> FLAGS =
      List.of("api", "code", "file", "parser", "tree", "util").stream()
          .map(name -> "--add-exports=jdk.compiler/com.sun.tools.javac." + name + "=ALL-UNNAMED")
          .toList();

  private final Engine engine;

  JavaFormatter() {
    this(source -> new Formatter().formatSourceAndFixImports(source));
  }

  JavaFormatter(final Engine engine) {
    this.engine = engine;
  }

  /**
   * Formats a class.
   *
   * @return the formatted source, or the formatter's problem if the source cannot be formatted
   * @throws io.github.testotter.model.TestotterException {@code TOE-907} if the formatter cannot
   *     access the Java compiler
   */
  Formatted format(final String source) {
    try {
      return new Formatted(Optional.of(engine.format(source)), Optional.empty());
    } catch (FormatterException e) {
      return new Formatted(Optional.empty(), Optional.of(e.getMessage()));
    } catch (IllegalAccessError e) {
      throw JavaErrors.formatterBlocked(missing(JavaFormatter.class.getModule()), e);
    }
  }

  /** The flags of {@link #FLAGS} whose package {@code jdk.compiler} does not export to a module. */
  static List<String> missing(final Module reader) {
    final Optional<Module> compiler = ModuleLayer.boot().findModule("jdk.compiler");
    final List<String> missing = new ArrayList<>();
    for (final String flag : FLAGS) {
      final String pkg = flag.substring(flag.indexOf('/') + 1, flag.lastIndexOf('='));
      if (compiler.filter(module -> module.isExported(pkg, reader)).isEmpty()) {
        missing.add(flag);
      }
    }
    return missing.isEmpty() ? FLAGS : missing;
  }

  /** The formatter itself. */
  @FunctionalInterface
  interface Engine {
    String format(String source) throws FormatterException;
  }

  /**
   * A formatted class or the formatter's problem.
   *
   * @param source the formatted source
   * @param problem why it cannot be formatted
   */
  record Formatted(Optional<String> source, Optional<String> problem) {}
}
