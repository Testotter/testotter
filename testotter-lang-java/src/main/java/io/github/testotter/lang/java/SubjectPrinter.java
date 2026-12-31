package io.github.testotter.lang.java;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.ImportDeclaration;
import com.github.javaparser.ast.Modifier.Keyword;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.body.AnnotationDeclaration;
import com.github.javaparser.ast.body.BodyDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.CompactConstructorDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.EnumConstantDeclaration;
import com.github.javaparser.ast.body.EnumDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.TypeDeclaration;
import com.github.javaparser.ast.comments.JavadocComment;
import com.github.javaparser.ast.nodeTypes.NodeWithModifiers;
import com.github.javaparser.ast.stmt.BlockStmt;
import com.github.javaparser.printer.DefaultPrettyPrinter;
import com.github.javaparser.printer.configuration.DefaultConfigurationOption;
import com.github.javaparser.printer.configuration.DefaultPrinterConfiguration;
import com.github.javaparser.printer.configuration.DefaultPrinterConfiguration.ConfigOption;
import io.github.testotter.lang.java.guardrail.ReferencedTypes;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.lang.ProjectLayout;
import io.github.testotter.spi.lang.SubjectModel;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Prints the canonical subject text (LLD §9.4): package, imports, the type with its Javadoc and
 * annotations, and its API members (public and protected; every non-private member of interfaces
 * and annotations) with method and constructor bodies replaced by {@code ;}. Other comments are
 * dropped and Javadoc is re-indented, so formatting does not change the text. Not thread-safe.
 */
final class SubjectPrinter {

  private static final String INDENT = "    ";
  private static final Pattern EMPTY_BODY = Pattern.compile("\\s*\\{\\s*}\\s*$");
  private static final Pattern JAVADOC_LINE = Pattern.compile("^\\s*\\*? ?");

  private final DefaultPrettyPrinter printer;

  SubjectPrinter() {
    this.printer = printer();
  }

  /** The unit-level subject model of a spec: its subject class (LLD §9.4). */
  static SubjectModel unitSubject(final Spec spec, final ProjectLayout layout) {
    final String subject =
        spec.subject()
            .orElseThrow(() -> JavaErrors.subjectNotFound(spec.path() + " has no 'subject'"));
    final JavaSources.Located located =
        JavaSources.find(layout.mainSources(), subject)
            .orElseThrow(() ->
                JavaErrors.subjectNotFound(
                    "subject " + subject + " of " + spec.path() + " is not in the main sources"));
    final String text =
        spec.contextBodies()
            ? located.text()
            : new SubjectPrinter().print(located.unit(), located.type());
    return new SubjectModel(
        text,
        JavaLanguageAdapter.sha256(text),
        List.of(JavaLanguageAdapter.relative(layout.projectDir(), located.file())),
        List.copyOf(ReferencedTypes.of(text)));
  }

  /**
   * A printer with 4-space indentation, {@code \n} line breaks and no comments (LLD §9.3, §9.4).
   */
  static DefaultPrettyPrinter printer() {
    final DefaultPrinterConfiguration configuration = new DefaultPrinterConfiguration();
    configuration.removeOption(new DefaultConfigurationOption(ConfigOption.PRINT_COMMENTS));
    configuration.removeOption(new DefaultConfigurationOption(ConfigOption.PRINT_JAVADOC));
    configuration.addOption(
        new DefaultConfigurationOption(ConfigOption.END_OF_LINE_CHARACTER, "\n"));
    return new DefaultPrettyPrinter(configuration);
  }

  String print(final CompilationUnit unit, final TypeDeclaration<?> type) {
    final StringBuilder out = new StringBuilder();
    unit.getPackageDeclaration()
        .ifPresent(p -> out.append("package ").append(p.getNameAsString()).append(";\n\n"));
    final List<ImportDeclaration> imports = unit.getImports();
    for (final ImportDeclaration declaration : imports) {
      out.append(printer.print(declaration).strip()).append('\n');
    }
    if (!imports.isEmpty()) {
      out.append('\n');
    }
    return out.append(type(type, "")).toString();
  }

  private String type(final TypeDeclaration<?> type, final String indent) {
    final TypeDeclaration<?> header = type.clone();
    header.getMembers().clear();
    final List<String> members = new ArrayList<>();
    if (header instanceof EnumDeclaration enumeration) {
      enumeration.getEntries().clear();
      members.addAll(constants((EnumDeclaration) type, indent + INDENT));
    }
    for (final BodyDeclaration<?> member : type.getMembers()) {
      if (isApi(member, type)) {
        members.add(member(member, indent + INDENT));
      }
    }
    return javadoc(type, indent)
        + indented(EMPTY_BODY.matcher(printer.print(header)).replaceFirst("") + " {", indent)
        + String.join("\n", members)
        + indent
        + "}\n";
  }

  private List<String> constants(final EnumDeclaration enumeration, final String indent) {
    final List<String> constants = new ArrayList<>();
    for (final EnumConstantDeclaration constant : enumeration.getEntries()) {
      final EnumConstantDeclaration copy = constant.clone();
      copy.getClassBody().clear();
      constants.add(javadoc(constant, indent) + indent + printer.print(copy).strip());
    }
    return constants.isEmpty() ? List.of() : List.of(String.join(",\n", constants) + ";\n");
  }

  private String member(final BodyDeclaration<?> member, final String indent) {
    if (member instanceof TypeDeclaration<?> nested) {
      return type(nested, indent);
    }
    final String text =
        switch (member.clone()) {
          case MethodDeclaration method -> printer.print(method.removeBody());
          case ConstructorDeclaration constructor ->
              EMPTY_BODY
                  .matcher(printer.print(constructor.setBody(new BlockStmt())))
                  .replaceFirst(";");
          case CompactConstructorDeclaration constructor ->
              EMPTY_BODY
                  .matcher(printer.print(constructor.setBody(new BlockStmt())))
                  .replaceFirst(";");
          case BodyDeclaration<?> other -> printer.print(other);
        };
    return javadoc(member, indent) + indented(text.strip(), indent);
  }

  /** Public and protected members; every non-private member of interfaces and annotations. */
  private static boolean isApi(final BodyDeclaration<?> member, final TypeDeclaration<?> owner) {
    if (!(member instanceof NodeWithModifiers<?> modifiers)
        || modifiers.hasModifier(Keyword.PRIVATE)) {
      return false;
    }
    final boolean implicitlyPublic =
        owner instanceof AnnotationDeclaration
            || (owner instanceof ClassOrInterfaceDeclaration declaration
                && declaration.isInterface());
    return implicitlyPublic
        || modifiers.hasModifier(Keyword.PUBLIC)
        || modifiers.hasModifier(Keyword.PROTECTED);
  }

  /** The node's Javadoc, re-indented, or empty. */
  private static String javadoc(final Node node, final String indent) {
    if (!(node.getComment().orElse(null) instanceof JavadocComment javadoc)) {
      return "";
    }
    final List<String> lines = new ArrayList<>();
    for (final String line : javadoc.getContent().split("\n", -1)) {
      lines.add(JAVADOC_LINE.matcher(line).replaceFirst("").stripTrailing());
    }
    while (!lines.isEmpty() && lines.get(0).isEmpty()) {
      lines.remove(0);
    }
    while (!lines.isEmpty() && lines.get(lines.size() - 1).isEmpty()) {
      lines.remove(lines.size() - 1);
    }
    final StringBuilder text = new StringBuilder(indent).append("/**\n");
    for (final String line : lines) {
      text.append(indent).append(line.isEmpty() ? " *" : " * " + line).append('\n');
    }
    return text.append(indent).append(" */\n").toString();
  }

  private static String indented(final String text, final String indent) {
    final StringBuilder out = new StringBuilder();
    for (final String line : text.split("\n", -1)) {
      out.append(indent).append(line).append('\n');
    }
    return out.toString();
  }
}
