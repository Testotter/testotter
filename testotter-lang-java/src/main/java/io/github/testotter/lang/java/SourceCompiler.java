package io.github.testotter.lang.java;

import io.github.testotter.spi.lang.CompileError;
import io.github.testotter.spi.lang.CompileResult;
import io.github.testotter.spi.lang.GeneratedFile;
import io.github.testotter.spi.lang.ProjectLayout;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;
import javax.tools.Diagnostic;
import javax.tools.DiagnosticCollector;
import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.SimpleJavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.StandardLocation;
import javax.tools.ToolProvider;

/**
 * Compiles generated test classes with the support sources in process (LLD §9.5). The classes go to
 * {@link ProjectLayout#outputDir()}, which is emptied first; diagnostics of kind {@code ERROR}
 * become {@link CompileError}s sorted by file and line.
 */
final class SourceCompiler {

  /** javac options (LLD §9.5): no annotation processing, debug info, no lint warnings. */
  static final List<String> OPTIONS =
      List.of("-encoding", "UTF-8", "-proc:none", "-g", "-implicit:none", "-Xlint:none");

  private final JavaCompiler compiler;

  SourceCompiler(final JavaCompiler compiler) {
    this.compiler = compiler;
  }

  /** The compiler of the running JDK, or {@code TOE-920} on a JRE. */
  static SourceCompiler system() {
    return of(ToolProvider.getSystemJavaCompiler());
  }

  /** A compiler over {@code compiler}, or {@code TOE-920} if there is none. */
  static SourceCompiler of(final JavaCompiler compiler) {
    if (compiler == null) {
      throw JavaErrors.noCompiler();
    }
    return new SourceCompiler(compiler);
  }

  CompileResult compile(final List<GeneratedFile> files, final ProjectLayout layout) {
    final Path output = layout.outputDir();
    CompileFiles.recreate(output);
    final List<JavaFileObject> units = new ArrayList<>();
    final DiagnosticCollector<JavaFileObject> diagnostics = new DiagnosticCollector<>();
    try (StandardJavaFileManager manager =
        compiler.getStandardFileManager(diagnostics, Locale.ROOT, StandardCharsets.UTF_8)) {
      manager.setLocationFromPaths(StandardLocation.CLASS_OUTPUT, List.of(output));
      manager.setLocationFromPaths(StandardLocation.CLASS_PATH, layout.compileClasspath());
      for (final GeneratedFile file : files) {
        final JavaFileObject unit =
            new GeneratedSource(
                file.path(), layout.projectDir().resolve(file.path()), file.source());
        units.add(unit);
      }
      for (final Path file : supportSources(layout.supportSources())) {
        for (final JavaFileObject unit : manager.getJavaFileObjects(file)) {
          units.add(unit);
        }
      }
      if (!units.isEmpty()) {
        compiler.getTask(null, manager, diagnostics, OPTIONS, null, units).call();
      }
    } catch (IOException e) {
      throw JavaErrors.outputFailed(output, e);
    }
    final Path unknown = layout.projectDir();
    return new CompileResult(
        diagnostics.getDiagnostics().stream()
            .filter(d -> d.getKind() == Diagnostic.Kind.ERROR)
            .map(d -> error(d, unknown))
            .sorted(
                Comparator.comparing((CompileError e) -> slashed(e.file()))
                    .thenComparingInt(CompileError::line))
            .toList());
  }

  /** The error of a diagnostic; {@code unknown} is its file if it has no source. */
  static CompileError error(final Diagnostic<? extends JavaFileObject> d, final Path unknown) {
    final long line = d.getLineNumber();
    return new CompileError(
        file(d.getSource(), unknown),
        line == Diagnostic.NOPOS ? 0 : (int) line,
        CompileFiles.normalize(d.getMessage(Locale.ROOT)));
  }

  /** The reported file: the given path of a generated file, else the source's file. */
  private static Path file(final JavaFileObject source, final Path unknown) {
    if (source == null) {
      return unknown;
    }
    return source instanceof GeneratedSource generated
        ? generated.reported
        : Path.of(source.toUri());
  }

  private static String slashed(final Path file) {
    return file.toString().replace('\\', '/');
  }

  /** Every {@code .java} file under the support roots, sorted by path per root. */
  private static List<Path> supportSources(final List<Path> roots) {
    final List<Path> files = new ArrayList<>();
    for (final Path root : roots) {
      if (!Files.isDirectory(root)) {
        continue;
      }
      try (Stream<Path> walk = Files.walk(root)) {
        walk.filter(p -> Files.isRegularFile(p) && p.toString().endsWith(".java"))
            .sorted(Comparator.comparing(p -> slashed(root.relativize(p))))
            .forEach(files::add);
      } catch (IOException e) {
        throw JavaErrors.unparseableSource(slashed(root), "the directory cannot be read", e);
      }
    }
    return files;
  }

  /** A source held in memory: generated files are compiled before they are written. */
  private static final class GeneratedSource extends SimpleJavaFileObject {
    private final Path reported;
    private final String source;

    GeneratedSource(final Path reported, final Path file, final String source) {
      super(uri(file), Kind.SOURCE);
      this.reported = reported;
      this.source = source;
    }

    private static URI uri(final Path file) {
      return file.toAbsolutePath().normalize().toUri();
    }

    @Override
    public CharSequence getCharContent(final boolean ignoreEncodingErrors) {
      return source;
    }
  }
}
