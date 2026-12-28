package io.github.testotter.lang.java;

import com.github.javaparser.ast.body.MethodDeclaration;
import io.github.testotter.model.ClauseId;
import io.github.testotter.model.Pending;
import io.github.testotter.spi.lang.MergeRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Builds the text of a merged class from its base class (LLD §10.6): replaces, deletes and appends
 * clause methods, edits their {@code @TestotterPending} and puts the union of the imports in place.
 */
final class Splicer {

  private static final String PENDING_IMPORT = "import io.github.testotter.junit.TestotterPending;";

  private Splicer() {}

  static String splice(
      final MergeRequest request,
      final ClassText base,
      final Optional<ClassText> existing,
      final Optional<ClassText> generated,
      final Map<ClauseId, ClauseMethod> chosen) {
    final List<Edit> edits = new ArrayList<>();
    final Map<ClauseId, MethodDeclaration> inBase = base.clauseMethods();
    inBase.forEach((id, method) -> {
      final ClauseMethod choice = chosen.get(id);
      final Offsets.Span span = base.offsets().span(method);
      if (choice == null) {
        edits.add(new Edit(span, ""));
      } else if (!choice.text().equals(base) || edited(request, id)) {
        edits.add(new Edit(span, text(request, id, choice)));
      }
    });
    final StringBuilder added = new StringBuilder();
    chosen.forEach((id, choice) -> {
      if (!inBase.containsKey(id)) {
        added.append('\n').append(text(request, id, choice)).append('\n');
      }
    });
    if (!added.isEmpty()) {
      edits.add(new Edit(new Offsets.Span(base.bodyEnd(), base.bodyEnd()), added.toString()));
    }
    edits.add(imports(request, base, existing, generated));
    final StringBuilder out = new StringBuilder(base.text());
    edits.stream()
        .sorted(Comparator.comparingInt((Edit edit) -> edit.span().start()).reversed())
        .forEach(edit -> out.replace(edit.span().start(), edit.span().end(), edit.text()));
    return out.toString();
  }

  /** The union of the imports of both classes, in place of the base's; unused ones go later. */
  private static Edit imports(
      final MergeRequest request,
      final ClassText base,
      final Optional<ClassText> existing,
      final Optional<ClassText> generated) {
    final Set<String> imports = new LinkedHashSet<>(base.imports());
    existing.ifPresent(text -> imports.addAll(text.imports()));
    generated.ifPresent(text -> imports.addAll(text.imports()));
    if (!request.pending().isEmpty()) {
      imports.add(PENDING_IMPORT);
    }
    final Offsets.Span span = base.importSpan();
    final String block = String.join("\n", imports);
    return new Edit(span, span.start() == span.end() ? "\n\n" + block + "\n" : block);
  }

  private static boolean edited(final MergeRequest request, final ClauseId id) {
    return request.pending().containsKey(id) || request.resolved().contains(id);
  }

  /** The text of a chosen method with its {@code @TestotterPending} edit. */
  private static String text(
      final MergeRequest request, final ClauseId id, final ClauseMethod choice) {
    final ClassText text = choice.text();
    final MethodDeclaration method = choice.method();
    final String source = text.of(method);
    final int start = text.offsets().start(method);
    final Optional<Offsets.Span> annotation =
        Annotations.find(method, "TestotterPending").map(text.offsets()::span);
    final Pending pending = request.pending().get(id);
    if (pending != null) {
      final String added = annotation(pending);
      return annotation
          .map(span -> replace(source, span, start, added))
          .orElseGet(() -> {
            final int at = text.offsets().begin(method) - start;
            return source.substring(0, at) + added + "\n" + source.substring(at);
          });
    }
    if (request.resolved().contains(id)) {
      return annotation.map(span -> replace(source, span, start, "")).orElse(source);
    }
    return source;
  }

  private static String replace(
      final String source, final Offsets.Span span, final int offset, final String text) {
    return source.substring(0, span.start() - offset)
        + text
        + source.substring(span.end() - offset);
  }

  private static String annotation(final Pending pending) {
    return "@TestotterPending(ticket = \""
        + pending.ticket().replace("\\", "\\\\").replace("\"", "\\\"")
        + "\", until = \""
        + pending.until()
        + "\")";
  }

  /** Replaces a span with a text. */
  private record Edit(Offsets.Span span, String text) {}
}
