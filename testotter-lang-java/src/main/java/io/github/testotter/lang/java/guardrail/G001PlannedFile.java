package io.github.testotter.lang.java.guardrail;

import com.github.javaparser.ast.body.TypeDeclaration;
import io.github.testotter.spi.guardrail.ClauseView;
import io.github.testotter.spi.guardrail.EffectiveSteeringView;
import io.github.testotter.spi.guardrail.GeneratedFileView;
import io.github.testotter.spi.guardrail.GuardrailViolation;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * G001: the output touches only the planned file under the managed sources, and its package and
 * class match that file. A source that does not parse is reported here.
 */
final class G001PlannedFile extends JavaRule {

  G001PlannedFile() {
    super("G001");
  }

  @Override
  List<GuardrailViolation> check(
      final JavaFile java,
      final GeneratedFileView file,
      final ClauseView clause,
      final EffectiveSteeringView steering) {
    final List<GuardrailViolation> violations = new ArrayList<>(location(file));
    if (!violations.isEmpty()) {
      return violations;
    }
    final Path relative = file.managedRoot().normalize().relativize(file.path().normalize());
    final Path parent = relative.getParent();
    final String expectedPackage = parent == null ? "" : slashes(parent).replace('/', '.');
    final String fileName = relative.getFileName().toString();
    final String expectedClass = fileName.substring(0, fileName.length() - ".java".length());
    if (!java.packageName().equals(expectedPackage)) {
      violations.add(
          at(
              java.unit().getPackageDeclaration().flatMap(Ast::line),
              "the package is '"
                  + java.packageName()
                  + "', but "
                  + slashes(file.path())
                  + " needs package '"
                  + expectedPackage
                  + "'"));
    }
    final boolean declared =
        java.unit().getTypes().stream()
            .map(TypeDeclaration::getNameAsString)
            .anyMatch(expectedClass::equals);
    if (!declared) {
      violations.add(
          at(
              Optional.empty(),
              "the file declares no top-level class " + expectedClass + "; return that class"));
    }
    return violations;
  }

  @Override
  List<GuardrailViolation> unparseable(final GeneratedFileView file, final JavaFile.Parsed parsed) {
    final List<GuardrailViolation> violations = new ArrayList<>(location(file));
    violations.add(at(parsed.line(), "the source does not parse: " + parsed.problem()));
    return violations;
  }

  private List<GuardrailViolation> location(final GeneratedFileView file) {
    final Path path = file.path().normalize();
    final Path root = file.managedRoot().normalize();
    final List<GuardrailViolation> violations = new ArrayList<>();
    if (path.isAbsolute() || !path.startsWith(root) || !slashes(path).endsWith(".java")) {
      violations.add(
          at(
              Optional.empty(),
              slashes(file.path())
                  + " is not a Java file under the managed sources "
                  + slashes(root)));
    } else if (!path.equals(file.plannedPath().normalize())) {
      violations.add(
          at(
              Optional.empty(),
              "the output targets "
                  + slashes(file.path())
                  + ", but the planned file is "
                  + slashes(file.plannedPath())
                  + "; return only the planned class"));
    }
    return violations;
  }

  private static String slashes(final Path path) {
    return path.toString().replace('\\', '/');
  }
}
