package io.github.testotter.agent.anthropic;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/**
 * A local stub of the Messages API on the loopback interface: {@code POST /v1/messages} answers the
 * queued responses in turn, then a default successful answer; any request under {@code /hang} never
 * gets an answer.
 */
// The stub serves requests on its own threads, as an HTTP server does.
@SuppressWarnings("PMD.DoNotUseThreads")
final class StubMessagesApi implements AutoCloseable {

  /** A minimal successful answer. */
  static final String OK =
      "{\"type\":\"message\",\"model\":\"claude-opus-5-6\",\"stop_reason\":\"end_turn\","
          + "\"content\":[{\"type\":\"text\",\"text\":\"{\\\"status\\\":\\\"ok\\\"}\"}],"
          + "\"usage\":{\"input_tokens\":1000,\"output_tokens\":500}}";

  /** One recorded request. */
  record Received(Map<String, List<String>> headers, String body) {
    String header(final String name) {
      return headers.entrySet().stream()
          .filter(entry -> entry.getKey().equalsIgnoreCase(name))
          .map(entry -> entry.getValue().get(0))
          .findFirst()
          .orElse("");
    }
  }

  private record Reply(int status, String body) {}

  private final HttpServer server;
  private final ExecutorService executor = Executors.newCachedThreadPool();
  private final CountDownLatch never = new CountDownLatch(1);
  private final Queue<Reply> replies = new ConcurrentLinkedQueue<>();
  private final Queue<Received> received = new ConcurrentLinkedQueue<>();

  StubMessagesApi() throws IOException {
    server = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
    server.setExecutor(executor);
    server.createContext("/v1/messages", this::answer);
    server.createContext("/hang", exchange -> hang());
    server.start();
  }

  /** The base URL of the stub. */
  String baseUrl() {
    return "http://127.0.0.1:" + server.getAddress().getPort();
  }

  /** Queues a reply. */
  StubMessagesApi reply(final int status, final String body) {
    replies.add(new Reply(status, body));
    return this;
  }

  /** The requests received so far. */
  List<Received> received() {
    return List.copyOf(received);
  }

  private void answer(final HttpExchange exchange) throws IOException {
    received.add(
        new Received(
            Map.copyOf(exchange.getRequestHeaders()),
            new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)));
    final Reply polled = replies.poll();
    final Reply reply = polled == null ? new Reply(200, OK) : polled;
    final byte[] bytes = reply.body().getBytes(StandardCharsets.UTF_8);
    exchange.getResponseHeaders().add("content-type", "application/json");
    exchange.sendResponseHeaders(reply.status(), bytes.length);
    try (OutputStream out = exchange.getResponseBody()) {
      out.write(bytes);
    }
  }

  private void hang() throws IOException {
    try {
      if (!never.await(1, TimeUnit.MINUTES)) {
        throw new IOException("stub waited a minute");
      }
    } catch (final InterruptedException e) {
      Thread.currentThread().interrupt();
    }
  }

  @Override
  public void close() {
    never.countDown();
    server.stop(0);
    executor.shutdownNow();
  }
}
