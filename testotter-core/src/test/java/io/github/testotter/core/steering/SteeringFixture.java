package io.github.testotter.core.steering;

import io.github.testotter.core.spec.FrontMatterParser;
import io.github.testotter.core.spec.SpecFile;
import io.github.testotter.core.spec.SpecParser;
import io.github.testotter.model.Spec;
import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

/** Specs and in-memory steering sources for resolver tests. */
final class SteeringFixture {

  private SteeringFixture() {}

  /** A spec of the level, naming the rule sets, with one clause {@code REFUND-001}. */
  static Spec spec(final String level, final String steering, final String clauseBody) {
    final String text =
        "---\ntestotter: 1\nlevel: "
            + level
            + "\nsubject: com.acme.Refunds\ndriver: http\nsteering: ["
            + steering
            + "]\n---\n## REFUND-001 Refund\n"
            + clauseBody;
    return SpecParser.parse(
            new SpecFile(
                "specs/refund.md",
                Path.of("specs/refund.md"),
                text,
                FrontMatterParser.parse(text).orElseThrow()))
        .spec()
        .orElseThrow();
  }

  static Spec unit(final String steering) {
    return spec("unit", steering, "Then it works\n");
  }

  /** A steering document with the given front matter lines and body. */
  static RuleSetDocument doc(final String origin, final String yaml, final String body) {
    return new RuleSetDocument(origin, "---\n" + yaml + "---\n" + body + "\n");
  }

  static Source source(
      final SteeringLayer layer, final int order, final String id, final RuleSetDocument... docs) {
    return new Source(layer, order, id, Arrays.asList(docs));
  }

  /** An in-memory source. */
  record Source(SteeringLayer layer, int order, String id, List<RuleSetDocument> docs)
      implements SteeringSource {

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public List<RuleSetDocument> load(final SteeringSourceContext context) {
      return docs;
    }
  }
}
