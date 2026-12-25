package io.github.testotter.tck.trivial;

import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import io.github.testotter.tck.SteeringSourceContract;
import java.util.List;

/** A trivial steering source passes {@link SteeringSourceContract}. */
class TrivialSteeringSourceTest extends SteeringSourceContract {

  @Override
  protected SteeringSource extension() {
    return new Trivial();
  }

  private static final class Trivial implements SteeringSource {
    @Override
    public String id() {
      return "trivial-steering-source";
    }

    @Override
    public String spiRange() {
      return "[0.1,1.0)";
    }

    @Override
    public List<RuleSetDocument> load(final SteeringSourceContext context) {
      return List.of();
    }
  }
}
