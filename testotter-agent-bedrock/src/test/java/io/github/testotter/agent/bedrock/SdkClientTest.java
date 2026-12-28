package io.github.testotter.agent.bedrock;

import static org.assertj.core.api.Assertions.assertThat;

import com.sun.net.httpserver.HttpServer;
import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import io.github.testotter.spi.agent.TransportRetry;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/**
 * The real SDK client against a loopback stub of the Converse API: the endpoint, region and signed
 * keys are used, and the SDK does not retry on its own (LLD §14.1).
 */
class SdkClientTest {

  private static final String ANSWER =
      "{\"output\":{\"message\":{\"role\":\"assistant\",\"content\":[{\"text\":\"{\\\"status\\\":"
          + "\\\"ok\\\"}\"}]}},\"stopReason\":\"end_turn\",\"usage\":{\"inputTokens\":10,"
          + "\"outputTokens\":5,\"totalTokens\":15},\"metrics\":{\"latencyMs\":1}}";

  private final Queue<String> paths = new ConcurrentLinkedQueue<>();
  private final Queue<String> authorizations = new ConcurrentLinkedQueue<>();
  private final Queue<Integer> statuses = new ConcurrentLinkedQueue<>(List.of(503, 200));
  private final HttpServer server;

  SdkClientTest() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.createContext(
        "/",
        exchange -> {
          paths.add(exchange.getRequestMethod() + " " + exchange.getRequestURI().getPath());
          authorizations.add(exchange.getRequestHeaders().getFirst("Authorization"));
          exchange.getRequestBody().readAllBytes();
          final int status = statuses.isEmpty() ? 200 : statuses.remove();
          final byte[] body =
              (status == 200 ? ANSWER : "{\"message\":\"unavailable\"}")
                  .getBytes(StandardCharsets.UTF_8);
          exchange.getResponseHeaders().add("Content-Type", "application/json");
          exchange.sendResponseHeaders(status, body.length);
          try (OutputStream out = exchange.getResponseBody()) {
            out.write(body);
          }
        });
    server.start();
  }

  @AfterEach
  void stop() {
    server.stop(0);
  }

  @Test
  void callsTheEndpointWithSignedKeysAndRetriesOnlyOnce() throws AgentException {
    final List<Duration> sleeps = new ArrayList<>();
    final BedrockAgentAdapterFactory factory =
        new BedrockAgentAdapterFactory(
            new TransportRetry(sleeps::add, Clock.systemUTC()), BedrockClients::sdk);
    final Map<String, String> settings =
        Keys.settings(
            "global.anthropic.claude-opus-5-6",
            "endpoint",
            "http://127.0.0.1:" + server.getAddress().getPort());

    final AgentResponse response;
    try (AgentAdapter adapter = factory.create(settings, Keys.fixed(BedrockCalls.KEYS))) {
      response =
          adapter.generate(
              new AgentRequest(
                  "sys",
                  "hi",
                  Path.of("w"),
                  Path.of("w/O.java"),
                  100,
                  Duration.ofSeconds(30),
                  Map.of()));
    }

    assertThat(response.rawText()).isEqualTo("{\"status\":\"ok\"}");
    assertThat(response.usage().inputTokens()).isEqualTo(10);
    assertThat(paths)
        .containsExactly(
            "POST /model/global.anthropic.claude-opus-5-6/converse",
            "POST /model/global.anthropic.claude-opus-5-6/converse");
    assertThat(authorizations)
        .allSatisfy(header ->
            assertThat(header).contains("Credential=AKIATEST/").contains("/eu-west-1/bedrock/"));
    assertThat(sleeps).containsExactly(Duration.ofSeconds(1));
  }
}
