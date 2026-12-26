package io.github.testotter.core.coverage;

import io.github.testotter.core.lock.LockEntry;
import io.github.testotter.core.lock.LockFile;
import io.github.testotter.model.Clause;
import io.github.testotter.model.LineRole;
import io.github.testotter.model.Spec;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/**
 * Writes {@code build/testotter/coverage/cobertura.xml} (LLD §11.4, O6): every spec is a class,
 * every spec directory a package, every clause line except prose a line.
 */
public final class CoberturaWriter {

  /** The document type declaration of Cobertura's {@code coverage-04} DTD. */
  public static final String DOCTYPE =
      "<!DOCTYPE coverage SYSTEM \"http://cobertura.sourceforge.net/xml/coverage-04.dtd\">";

  /** The {@code version} attribute: the Testotter Cobertura mapping, format 1. */
  public static final String VERSION = "testotter-1";

  private CoberturaWriter() {}

  /**
   * Renders a coverage report as Cobertura XML.
   *
   * @param report the coverage report
   * @param specs the parsed specs of the report, for the step lines
   * @param locks the lock files by spec path, for {@code assertedThenSteps}
   * @param source the project directory, written as the only {@code <source>}
   * @param timestamp the {@code timestamp} attribute, in epoch milliseconds
   * @return the XML, with {@code \n} line breaks and a final line break
   * @throws IllegalArgumentException if a clause of the report is not in {@code specs}
   */
  public static String toXml(
      final CoverageReport report,
      final List<Spec> specs,
      final Map<String, LockFile> locks,
      final String source,
      final Instant timestamp) {
    final SpecClauses clauses = new SpecClauses(specs);
    final SortedMap<String, SortedMap<String, CoberturaLines>> packages = new TreeMap<>();
    for (final ClauseCoverage coverage : report.clauses()) {
      final Clause clause = clauses.get(coverage.spec(), coverage.clause());
      packages
          .computeIfAbsent(packageName(coverage.spec()), name -> new TreeMap<>())
          .computeIfAbsent(coverage.spec(), path -> new CoberturaLines())
          .add(coverage, asserted(clause, entry(locks, coverage)));
    }
    final CoberturaLines total = new CoberturaLines();
    packages.values().forEach(classes -> classes.values().forEach(total::addAll));
    final XmlText xml = new XmlText();
    xml.line(0, "<?xml version=\"1.0\" encoding=\"UTF-8\"?>");
    xml.line(0, DOCTYPE);
    xml.line(
        0,
        "<coverage line-rate=\"%s\" branch-rate=\"%s\" lines-covered=\"%d\" lines-valid=\"%d\""
                .formatted(
                    total.lineRate(), total.branchRate(), total.linesCovered(), total.linesValid())
            + " branches-covered=\"%d\" branches-valid=\"%d\" complexity=\"0\""
                .formatted(total.branchesCovered(), total.branchesValid())
            + " version=\"%s\" timestamp=\"%d\">".formatted(VERSION, timestamp.toEpochMilli()));
    xml.line(1, "<sources>");
    xml.line(2, "<source>" + XmlText.escape(source) + "</source>");
    xml.line(1, "</sources>");
    xml.line(1, "<packages>");
    packages.forEach((name, classes) -> writePackage(xml, name, classes));
    xml.line(1, "</packages>");
    xml.line(0, "</coverage>");
    return xml.toString();
  }

  /**
   * Writes {@code cobertura.xml}, creating parent directories.
   *
   * @param file the target file
   * @param xml the XML from {@link #toXml}
   * @throws IOException if the file cannot be written
   */
  public static void write(final Path file, final String xml) throws IOException {
    Files.createDirectories(file.toAbsolutePath().getParent());
    Files.writeString(file, xml, StandardCharsets.UTF_8);
  }

  private static void writePackage(
      final XmlText xml, final String name, final SortedMap<String, CoberturaLines> classes) {
    final CoberturaLines lines = new CoberturaLines();
    classes.values().forEach(lines::addAll);
    xml.line(
        2,
        "<package name=\"%s\" line-rate=\"%s\" branch-rate=\"%s\" complexity=\"0\">"
            .formatted(XmlText.escape(name), lines.lineRate(), lines.branchRate()));
    xml.line(3, "<classes>");
    classes.forEach((spec, specLines) -> writeClass(xml, spec, specLines));
    xml.line(3, "</classes>");
    xml.line(2, "</package>");
  }

  private static void writeClass(final XmlText xml, final String spec, final CoberturaLines lines) {
    xml.line(
        4,
        "<class name=\"%s\" filename=\"%s\" line-rate=\"%s\" branch-rate=\"%s\" complexity=\"0\">"
            .formatted(
                XmlText.escape(className(spec)),
                XmlText.escape(spec),
                lines.lineRate(),
                lines.branchRate()));
    xml.line(5, "<methods/>");
    xml.line(5, "<lines>");
    lines.forEach(line -> xml.line(6, line.xml()));
    xml.line(5, "</lines>");
    xml.line(4, "</class>");
  }

  /** {@code specs/payment/refund.md} is in package {@code specs.payment}. */
  static String packageName(final String spec) {
    final int slash = spec.lastIndexOf('/');
    return slash < 0 ? "" : spec.substring(0, slash).replace('/', '.');
  }

  /** {@code specs/payment/refund.md} is class {@code refund}. */
  static String className(final String spec) {
    final String file = spec.substring(spec.lastIndexOf('/') + 1);
    return file.endsWith(".md") ? file.substring(0, file.length() - ".md".length()) : file;
  }

  private static Optional<LockEntry> entry(
      final Map<String, LockFile> locks, final ClauseCoverage coverage) {
    return Optional.ofNullable(locks.get(coverage.spec()))
        .map(lock -> lock.clauses().get(coverage.clause()));
  }

  /** Maps the asserted step indexes to the current lines of their {@code Then} steps. */
  private static Set<Integer> asserted(final Clause clause, final Optional<LockEntry> entry) {
    final Set<Integer> lines = new HashSet<>();
    final List<Integer> steps = entry.map(LockEntry::assertedThenSteps).orElse(List.of());
    for (final int index : steps) {
      if (index >= 0 && index < clause.steps().size()) {
        final int line = clause.steps().get(index).line();
        if (clause.lineRoles().get(line) == LineRole.THEN) {
          lines.add(line);
        }
      }
    }
    return lines;
  }
}
