package io.github.testotter.tck.trivial;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentAdapterFactory;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.Usage;
import io.github.testotter.spi.credentials.CredentialProvider;
import java.math.BigDecimal;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/**
 * A trivial in-test agent adapter factory: it answers {@code {"status":"ok"}}, or with the setting
 * {@code backend: unresponsive} waits for an answer that never comes until the request timeout.
 * {@link Flaw}s break one contract check each.
 */
final class TrivialAgent implements AgentAdapterFactory {

  private static final System.Logger LOG = System.getLogger(TrivialAgent.class.getName());

  /** One way to break the contract. */
  enum Flaw {
    BLANK_MODEL,
    IGNORES_TIMEOUT,
    ANSWERS_AFTER_CLOSE,
    LOGS_SECRET,
    SHOWS_SECRET,
    SECRET_IN_ERROR
  }

  private final Set<Flaw> flaws;

  TrivialAgent(final Flaw... flaws) {
    this.flaws = flaws.length == 0 ? EnumSet.noneOf(Flaw.class) : EnumSet.of(flaws[0], flaws);
  }

  @Override
  public String id() {
    return "trivial-agent";
  }

  @Override
  public String spiRange() {
    return "[0.1,1.0)";
  }

  @Override
  public AgentAdapter create(
      final Map<String, String> settings, final CredentialProvider credentials) {
    final String apiKey =
        credentials.resolve("trivial.apiKey").map(credential -> credential.secret()).orElse("");
    return new Adapter("unresponsive".equals(settings.get("backend")), apiKey);
  }

  private final class Adapter implements AgentAdapter {

    private final boolean unresponsive;
    private final String apiKey;
    private final CountDownLatch never = new CountDownLatch(1);
    private boolean closed;

    Adapter(final boolean unresponsive, final String apiKey) {
      this.unresponsive = unresponsive;
      this.apiKey = apiKey;
    }

    @Override
    public String id() {
      return "trivial-agent";
    }

    @Override
    public AgentKind kind() {
      return AgentKind.MODEL;
    }

    @Override
    public AgentResponse generate(final AgentRequest request) throws AgentException {
      if (closed && !flaws.contains(Flaw.ANSWERS_AFTER_CLOSE)) {
        throw new IllegalStateException("adapter is closed");
      }
      LOG.log(
          System.Logger.Level.DEBUG,
          "calling the trivial backend with key {0}",
          flaws.contains(Flaw.LOGS_SECRET) ? apiKey : "***");
      if (unresponsive && !flaws.contains(Flaw.IGNORES_TIMEOUT)) {
        awaitTimeout(request);
      }
      return new AgentResponse(
          "{\"status\":\"ok\"}",
          Optional.empty(),
          new Usage(10, 5, new BigDecimal("0.001")),
          flaws.contains(Flaw.BLANK_MODEL) ? " " : "trivial-model");
    }

    // Waiting for the timeout and keeping the interrupt flag is what the adapter is for.
    @SuppressWarnings("PMD.DoNotUseThreads")
    private void awaitTimeout(final AgentRequest request) throws AgentException {
      try {
        if (!never.await(request.timeout().toMillis(), TimeUnit.MILLISECONDS)) {
          final String key = flaws.contains(Flaw.SECRET_IN_ERROR) ? " with key " + apiKey : "";
          throw new AgentException("trivial backend timed out" + key, null);
        }
      } catch (final InterruptedException e) {
        Thread.currentThread().interrupt();
        throw new AgentException("interrupted", e);
      }
    }

    @Override
    public void close() {
      closed = true;
    }

    @Override
    public String toString() {
      return flaws.contains(Flaw.SHOWS_SECRET) ? "trivial adapter " + apiKey : "trivial adapter";
    }
  }
}
