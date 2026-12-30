package com.acme.testotter.context;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.testotter.spi.context.ContentKind;
import io.github.testotter.spi.context.ContentOrigin;
import io.github.testotter.spi.context.ContextDecision;
import io.github.testotter.spi.context.ContextPurpose;
import io.github.testotter.spi.context.FileDecision;
import io.github.testotter.spi.context.GenerationContextView;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class AcmeRedactionPolicyTest {

  private final AcmeRedactionPolicy policy = new AcmeRedactionPolicy();
  private final ContentOrigin origin = new ContentOrigin(ContentKind.SOURCE_FILE, Optional.empty());

  @Test
  void redactsEveryCustomerId() {
    assertThat(policy.transform("for ACME-CUST-004211, then ACME-CUST-123456.", origin))
        .isEqualTo("for [REDACTED], then [REDACTED].");
  }

  @Test
  void keepsTextThatIsNoCustomerId() {
    final String text = "ACME-CUST-12345 ACME-CUST-1234567 XACME-CUST-123456 acme-cust-123456";

    assertThat(policy.transform(text, origin)).isEqualTo(text);
  }

  @Test
  void admitsEveryFileAndAllowsEveryContext() {
    assertThat(policy.admitFile(Path.of("src/main/java/A.java"), ContextPurpose.SUBJECT))
        .isEqualTo(FileDecision.allow());
    assertThat(policy.review(new GenerationContextView("specs/a.md", List.of(), List.of(), 0)))
        .isEqualTo(ContextDecision.allow());
    assertThat(policy.id()).isEqualTo("acme-redaction");
    assertThat(policy.spiRange()).isEqualTo("[0.1,1.0)");
  }
}
