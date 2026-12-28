package io.github.testotter.tck.trivial;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.tck.AgentAdapterContract;
import io.github.testotter.tck.trivial.TrivialAgent.Flaw;
import java.nio.file.Path;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** {@link AgentAdapterContract} fails broken adapters. */
// These tests call the contract checks directly to prove that each one fails on a broken adapter.
@SuppressWarnings("JUnitMethodInvoked")
class AgentContractFailureTest {

  @TempDir private Path dir;

  @Test
  void aBlankModelIdFails() {
    assertThatThrownBy(() -> contract(Flaw.BLANK_MODEL).generateReturnsUsage(dir))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void ignoringTheTimeoutFails() {
    assertThatThrownBy(() -> contract(Flaw.IGNORES_TIMEOUT).generateHonoursTimeout(dir))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void answeringAfterCloseFails() {
    assertThatThrownBy(() -> contract(Flaw.ANSWERS_AFTER_CLOSE).closeReleasesResources(dir))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void aFailingResourceCheckFails() {
    final AgentAdapterContract contract =
        new AgentAdapterContract() {
          @Override
          protected AgentAdapterFactory extension() {
            return new TrivialAgent();
          }

          @Override
          protected void assertResourcesReleased(final AgentAdapter adapter) {
            throw new AssertionError("still open");
          }
        };

    assertThatThrownBy(() -> contract.closeReleasesResources(dir))
        .isInstanceOf(AssertionError.class)
        .hasMessage("still open");
  }

  @Test
  void loggingTheSecretFails() {
    assertThatThrownBy(() -> contract(Flaw.LOGS_SECRET).credentialsAreNeverLogged(dir))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void showingTheSecretFails() {
    assertThatThrownBy(() -> contract(Flaw.SHOWS_SECRET).credentialsAreNeverLogged(dir))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void aSecretInAnErrorMessageFails() {
    assertThatThrownBy(() -> contract(Flaw.SECRET_IN_ERROR).credentialsAreNeverLogged(dir))
        .isInstanceOf(AssertionError.class);
  }

  @Test
  void withoutUnresponsiveSettingsTheTimeoutCheckIsSkipped() {
    final AgentAdapterContract contract =
        new AgentAdapterContract() {
          @Override
          protected AgentAdapterFactory extension() {
            return new TrivialAgent(Flaw.IGNORES_TIMEOUT);
          }
        };

    assertThatCode(() -> contract.generateHonoursTimeout(dir)).doesNotThrowAnyException();
  }

  private static AgentAdapterContract contract(final Flaw flaw) {
    return new AgentAdapterContract() {
      @Override
      protected AgentAdapterFactory extension() {
        return new TrivialAgent(flaw);
      }

      @Override
      protected Optional<Map<String, String>> unresponsiveSettings() {
        return Optional.of(Map.of("backend", "unresponsive"));
      }
    };
  }
}
