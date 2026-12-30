package com.acme.testotter;

import static org.assertj.core.api.Assertions.assertThat;

import com.acme.testotter.audit.AcmeAuditSink;
import com.acme.testotter.context.AcmeRedactionPolicy;
import com.acme.testotter.guardrail.AcmeInternalHostRule;
import com.acme.testotter.policy.AcmeModelPolicy;
import com.acme.testotter.steering.AcmeSteeringSource;
import io.github.testotter.spi.TestotterExtension;
import io.github.testotter.spi.audit.AuditSink;
import io.github.testotter.spi.context.ContextPolicy;
import io.github.testotter.spi.guardrail.GuardrailRule;
import io.github.testotter.spi.policy.PolicyEnforcer;
import io.github.testotter.spi.steering.SteeringSource;
import java.util.List;
import java.util.ServiceLoader;
import org.junit.jupiter.api.Test;

/** Every Acme extension is registered for {@code ServiceLoader} under its SPI. */
class ServiceRegistrationTest {

  private static <T extends TestotterExtension> List<Class<? extends T>> loaded(
      final Class<T> spi) {
    return ServiceLoader.load(spi).stream().map(ServiceLoader.Provider::type).toList();
  }

  @Test
  void eachSpiFindsItsAcmeExtension() {
    assertThat(loaded(PolicyEnforcer.class)).containsExactly(AcmeModelPolicy.class);
    assertThat(loaded(AuditSink.class)).containsExactly(AcmeAuditSink.class);
    assertThat(loaded(ContextPolicy.class)).containsExactly(AcmeRedactionPolicy.class);
    assertThat(loaded(GuardrailRule.class)).containsExactly(AcmeInternalHostRule.class);
    assertThat(loaded(SteeringSource.class)).containsExactly(AcmeSteeringSource.class);
  }
}
