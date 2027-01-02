package io.github.testotter.agent.scripted;

import io.github.testotter.spi.agent.AgentAdapter;
import io.github.testotter.spi.agent.AgentException;
import io.github.testotter.spi.agent.AgentKind;
import io.github.testotter.spi.agent.AgentRequest;
import io.github.testotter.spi.agent.AgentResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.stream.Collectors;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Replays the canned response of a request (LLD §14.1). The script of a request is the file {@code
 * <clauseIds>.<attempt>.json} in the script directory, where {@code <clauseIds>} are the request's
 * {@code metadata["clauseIds"]} (comma-separated), sorted and joined with {@code +}, and {@code
 * <attempt>} is {@code metadata["attempt"]}, for example {@code REFUND-003+REFUND-004.2.json}. The
 * file holds {@code {"response": …, "usage": {…}, "modelId": "…"}}: a string response is returned
 * verbatim, an object response as compact JSON; {@code usage} defaults to zero and {@code modelId}
 * to {@code scripted}.
 */
final class ScriptedAgentAdapter implements AgentAdapter {

  static final JsonMapper JSON = JsonMapper.builder().build();

  private final Path dir;
  private boolean closed;

  ScriptedAgentAdapter(final Path dir) {
    this.dir = dir;
  }

  @Override
  public String id() {
    return ScriptedAgentAdapterFactory.EXTENSION_ID;
  }

  @Override
  public AgentKind kind() {
    return AgentKind.MODEL;
  }

  @Override
  public AgentResponse generate(final AgentRequest request) throws AgentException {
    if (closed) {
      throw new IllegalStateException("the scripted adapter is closed");
    }
    final Path file = request.workDir().resolve(dir).resolve(fileName(request)).toAbsolutePath();
    final String content;
    try {
      content = Files.readString(file, StandardCharsets.UTF_8);
    } catch (final NoSuchFileException e) {
      throw new AgentException("no scripted response: expected the file " + slashes(file), e);
    } catch (final IOException e) {
      throw new AgentException("cannot read the scripted response " + slashes(file), e);
    }
    try {
      return Script.response(JSON.readTree(content));
    } catch (final JacksonException | IllegalArgumentException e) {
      throw new AgentException(
          "malformed scripted response " + slashes(file) + ": " + e.getMessage(), e);
    }
  }

  /** The script file name of a request: sorted clause IDs joined with {@code +}, the attempt. */
  static String fileName(final AgentRequest request) throws AgentException {
    final String clauseIds = metadata(request, "clauseIds");
    final String attempt = metadata(request, "attempt");
    final String clauses =
        Arrays.stream(clauseIds.split(",", -1))
            .map(String::strip)
            .sorted()
            .collect(Collectors.joining("+"));
    return clauses + "." + attempt + ".json";
  }

  private static String metadata(final AgentRequest request, final String key)
      throws AgentException {
    final String value = request.metadata().getOrDefault(key, "").strip();
    if (value.isEmpty()) {
      throw new AgentException(
          "the scripted adapter needs metadata \"" + key + "\" to find the response", null);
    }
    return value;
  }

  private static String slashes(final Path file) {
    return file.toString().replace('\\', '/');
  }

  @Override
  public void close() {
    closed = true;
  }

  @Override
  public String toString() {
    return "scripted agent adapter (" + slashes(dir) + ")";
  }
}
