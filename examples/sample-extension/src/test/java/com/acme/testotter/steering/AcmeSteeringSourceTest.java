package com.acme.testotter.steering;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.steering.RuleSetDocument;
import io.github.testotter.spi.steering.SteeringLayer;
import io.github.testotter.spi.steering.SteeringSourceContext;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;

class AcmeSteeringSourceTest {

  private final AcmeSteeringSource source = new AcmeSteeringSource();

  @Test
  void loadsTheAcmeConventionsForEverySpec() {
    final List<RuleSetDocument> documents = source.load(new SteeringSourceContext(Path.of(".")));

    assertThat(documents)
        .singleElement()
        .satisfies(document -> {
          assertThat(document.origin()).isEqualTo("acme-steering/acme-conventions.md");
          assertThat(document.content())
              .startsWith("---\nid: acme-conventions\n")
              .doesNotContain("optional", "appliesTo")
              .contains("X-ACME-001");
        });
    assertThat(source.layer()).isEqualTo(SteeringLayer.PACK);
    assertThat(source.id()).isEqualTo("acme-steering");
    assertThat(source.spiRange()).isEqualTo("[0.1,1.0)");
  }
}
