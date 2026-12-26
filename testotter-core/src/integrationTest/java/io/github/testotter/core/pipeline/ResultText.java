package io.github.testotter.core.pipeline;

import io.github.testotter.core.verify.ClauseVerdict;
import io.github.testotter.core.verify.TestVerdict;
import io.github.testotter.core.verify.VerifyResult;
import io.github.testotter.core.verify.VerifyState;
import java.util.Map;
import java.util.TreeMap;

/** Text and map forms of a {@link VerifyResult} for golden files and comparisons. */
final class ResultText {

  private ResultText() {}

  /** Every verdict as {@code clause <spec> <id>} or {@code test <id>} → state. */
  static Map<String, VerifyState> states(final VerifyResult result) {
    final Map<String, VerifyState> states = new TreeMap<>();
    for (final ClauseVerdict verdict : result.clauses()) {
      states.put("clause " + verdict.spec() + " " + verdict.clause(), verdict.state());
    }
    for (final TestVerdict verdict : result.tests()) {
      states.put("test " + verdict.test(), verdict.state());
    }
    return states;
  }

  static String render(final VerifyResult result) {
    final StringBuilder out = new StringBuilder(512);
    for (final ClauseVerdict verdict : result.clauses()) {
      out.append("clause ")
          .append(verdict.spec())
          .append(' ')
          .append(verdict.clause())
          .append(' ')
          .append(verdict.state())
          .append(' ')
          .append(verdict.tests())
          .append('\n');
    }
    for (final TestVerdict verdict : result.tests()) {
      out.append("test ").append(verdict.test()).append(' ').append(verdict.state()).append('\n');
    }
    result
        .baselineCanShrink()
        .forEach(id -> out.append("baseline-can-shrink ").append(id).append('\n'));
    return out.toString();
  }
}
