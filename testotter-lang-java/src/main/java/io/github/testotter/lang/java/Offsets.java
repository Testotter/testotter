package io.github.testotter.lang.java;

import com.github.javaparser.Position;
import com.github.javaparser.ast.Node;
import com.github.javaparser.ast.comments.Comment;
import java.util.ArrayList;
import java.util.List;

/**
 * Offsets of parsed nodes in a text whose lines end with {@code \n} (LLD §10.6).
 *
 * @param lineStarts the offset of the first character of every line
 */
record Offsets(List<Integer> lineStarts) {

  Offsets {
    lineStarts = List.copyOf(lineStarts);
  }

  static Offsets of(final String text) {
    final List<Integer> starts = new ArrayList<>();
    starts.add(0);
    for (int i = 0; i < text.length(); i++) {
      if (text.charAt(i) == '\n') {
        starts.add(i + 1);
      }
    }
    return new Offsets(starts);
  }

  /** The span of a node with its comment. */
  Span span(final Node node) {
    return new Span(start(node), end(node));
  }

  /** The offset where a node starts, at its comment if it has one. */
  int start(final Node node) {
    final int begin = begin(node);
    return node.getComment()
        .flatMap(Comment::getBegin)
        .map(this::offset)
        .filter(offset -> offset < begin)
        .orElse(begin);
  }

  /** The offset of a node's first character, after its comment. */
  int begin(final Node node) {
    return offset(node.getBegin().orElseThrow());
  }

  /** The offset after a node's last character. */
  int end(final Node node) {
    return offset(node.getEnd().orElseThrow()) + 1;
  }

  private int offset(final Position position) {
    return lineStarts.get(position.line - 1) + position.column - 1;
  }

  /**
   * A range of the text.
   *
   * @param start the first offset
   * @param end the offset after the range
   */
  record Span(int start, int end) {}
}
