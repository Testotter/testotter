package io.github.testotter.spi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNoException;

import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSource;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

/** Default methods of the SPI interfaces. */
class DefaultsTest {

  private static final class Pack implements SteeringSource {
    @Override
    public String id() {
      return "pack";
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

  @Test
  void extensionDefaultsToOrderZeroAndNoOpInit() {
    final Pack pack = new Pack();

    assertThat(pack.order()).isZero();
    assertThatNoException().isThrownBy(() -> pack.init(new ExtensionContext("pack", Map.of())));
  }

  @Test
  void steeringSourceDefaultsToPackLayer() {
    assertThat(new Pack().layer()).isEqualTo(SteeringLayer.PACK);
  }
}
